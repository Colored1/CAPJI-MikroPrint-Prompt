package com.capji.mikroprint.data.remote.mikrotik

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.security.MessageDigest

/** خطأ أرجعه الراوتر (!trap أو !fatal). */
class MikroTikException(message: String, val fatal: Boolean = false) : IOException(message)

/** رد أمر واحد: صفوف !re وخصائص !done. */
data class ApiResponse(
    val rows: List<Map<String, String>>,
    val done: Map<String, String>,
)

/**
 * ترميز كلمات بروتوكول MikroTik API.
 * كل كلمة = طولها (1 إلى 5 بايت) ثم محتواها. الجملة تنتهي بكلمة طولها صفر.
 */
object ApiCodec {
    private const val MAX_WORD = 4 * 1024 * 1024

    fun writeLength(out: OutputStream, length: Int) {
        require(length >= 0)
        when {
            length < 0x80 -> out.write(length)
            length < 0x4000 -> writeBytes(out, length or 0x8000, 2)
            length < 0x200000 -> writeBytes(out, length or 0xC00000, 3)
            length < 0x10000000 -> writeBytes(out, length or 0xE0000000.toInt(), 4)
            else -> {
                out.write(0xF0)
                writeBytes(out, length, 4)
            }
        }
    }

    private fun writeBytes(out: OutputStream, value: Int, count: Int) {
        for (i in count - 1 downTo 0) out.write((value ushr (8 * i)) and 0xFF)
    }

    fun readLength(input: InputStream): Int {
        val first = readByte(input)
        val (extra, start) = when {
            first < 0x80 -> 0 to first
            first < 0xC0 -> 1 to (first and 0x3F)
            first < 0xE0 -> 2 to (first and 0x1F)
            first < 0xF0 -> 3 to (first and 0x0F)
            first == 0xF0 -> 4 to 0
            else -> throw IOException("بايت تحكم غير معروف من الراوتر: $first")
        }
        var length = start
        repeat(extra) { length = (length shl 8) or readByte(input) }
        if (length < 0 || length > MAX_WORD) throw IOException("طول كلمة غير منطقي: $length")
        return length
    }

    private fun readByte(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw EOFException("أغلق الراوتر الاتصال")
        return b
    }

    fun writeSentence(out: OutputStream, words: List<String>, charset: Charset = Charsets.UTF_8) {
        for (word in words) {
            val bytes = word.toByteArray(charset)
            writeLength(out, bytes.size)
            out.write(bytes)
        }
        out.write(0)
        out.flush()
    }

    fun readSentence(input: InputStream): List<String> {
        val words = ArrayList<String>()
        while (true) {
            val length = readLength(input)
            if (length == 0) return words
            val bytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val n = input.read(bytes, read, length - read)
                if (n < 0) throw EOFException("انقطع الاتصال أثناء القراءة")
                read += n
            }
            words.add(decode(bytes))
        }
    }

    /** UTF-8 أولاً، وإلا Windows-1256 (الأسماء العربية المدخلة من Winbox). */
    private fun decode(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1256"))
    }
}

/**
 * عميل MikroTik API عبر TCP (المنفذ 8728) لإصداري RouterOS v6 و v7.
 * تنبيه: المنفذ 8728 غير مشفر، استخدمه داخل شبكتك المحلية فقط.
 */
class MikroTikApiClient(
    private val host: String,
    private val port: Int = DEFAULT_PORT,
    private val connectTimeoutMs: Int = 8_000,
    private val readTimeoutMs: Int = 20_000,
) : Closeable {

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private val mutex = Mutex()

    suspend fun connect() = withContext(Dispatchers.IO) {
        close()
        val s = Socket()
        try {
            s.connect(InetSocketAddress(host, port), connectTimeoutMs)
            s.soTimeout = readTimeoutMs
            input = BufferedInputStream(s.getInputStream())
            output = BufferedOutputStream(s.getOutputStream())
            socket = s
        } catch (e: IOException) {
            s.close()
            throw e
        }
    }

    /**
     * تسجيل الدخول:
     * - من 6.43 فما فوق (وكل v7): الاسم وكلمة المرور مباشرة.
     * - الأقدم: يرد الراوتر بتحدٍّ (ret) ونرسل بصمة MD5.
     */
    suspend fun login(username: String, password: String) {
        val first = execute("/login", mapOf("name" to username, "password" to password))
        val challenge = first.done["ret"] ?: return
        execute("/login", mapOf("name" to username, "response" to md5Response(password, challenge)))
    }

    /**
     * ينفذ أمراً وينتظر !done.
     * @param args خصائص الأمر (=key=value)
     * @param queries شروط الفلترة (?key=value)
     */
    suspend fun execute(
        command: String,
        args: Map<String, String> = emptyMap(),
        queries: Map<String, String> = emptyMap(),
    ): ApiResponse = mutex.withLock {
        withContext(Dispatchers.IO) {
            val out = output ?: throw IOException("غير متصل بالراوتر")
            val inp = input ?: throw IOException("غير متصل بالراوتر")
            val words = buildList {
                add(command)
                args.forEach { (k, v) -> add("=$k=$v") }
                queries.forEach { (k, v) -> add("?$k=$v") }
            }
            try {
                ApiCodec.writeSentence(out, words)
                readResponse(inp)
            } catch (e: MikroTikException) {
                if (e.fatal) close()
                throw e
            } catch (e: IOException) {
                close() // الاتصال لم يعد متزامناً
                throw e
            }
        }
    }

    private fun readResponse(inp: InputStream): ApiResponse {
        val rows = ArrayList<Map<String, String>>()
        var trap: String? = null
        while (true) {
            val sentence = ApiCodec.readSentence(inp)
            if (sentence.isEmpty()) continue
            val attrs = parseAttributes(sentence)
            when (sentence.first()) {
                "!re" -> rows.add(attrs)
                "!trap" -> trap = attrs["message"] ?: "خطأ غير معروف"
                "!fatal" -> throw MikroTikException(
                    sentence.drop(1).joinToString(" ").ifBlank { "خطأ قاتل" },
                    fatal = true,
                )
                "!done" -> {
                    trap?.let { throw MikroTikException(it) }
                    return ApiResponse(rows, attrs)
                }
                // !empty (RouterOS 7.18+): لا توجد بيانات، ويتبعه !done
            }
        }
    }

    private fun parseAttributes(sentence: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (word in sentence.drop(1)) {
            if (!word.startsWith("=")) continue
            val split = word.indexOf('=', 1)
            if (split > 0) map[word.substring(1, split)] = word.substring(split + 1)
        }
        return map
    }

    override fun close() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    companion object {
        const val DEFAULT_PORT = 8728

        fun md5Response(password: String, challengeHex: String): String {
            val challenge = challengeHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val md5 = MessageDigest.getInstance("MD5")
            md5.update(0)
            md5.update(password.toByteArray(Charsets.UTF_8))
            md5.update(challenge)
            return "00" + md5.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        }
    }
}
