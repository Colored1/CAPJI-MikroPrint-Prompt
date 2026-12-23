package com.capji.mikroprint

import com.capji.mikroprint.data.remote.mikrotik.ApiCodec
import com.capji.mikroprint.data.remote.mikrotik.MikroTikApiClient
import com.capji.mikroprint.data.remote.mikrotik.MikroTikException
import com.capji.mikroprint.data.remote.mikrotik.count
import com.capji.mikroprint.data.remote.mikrotik.printAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import kotlin.concurrent.thread

/** اختبارات البروتوكول ضد راوتر وهمي. */
class MikroTikApiClientTest {

    @Test
    fun lengthEncodingRoundTrips() {
        val sizes = mapOf(0 to 1, 127 to 1, 128 to 2, 16383 to 2, 16384 to 3, 2097151 to 3, 2097152 to 4)
        for ((value, bytes) in sizes) {
            val out = ByteArrayOutputStream()
            ApiCodec.writeLength(out, value)
            assertEquals("size of $value", bytes, out.size())
            assertEquals(value, ApiCodec.readLength(ByteArrayInputStream(out.toByteArray())))
        }
    }

    @Test
    fun arabicSentenceRoundTrips() {
        val words = listOf("!re", "=name=شبكة كابجي", "=comment=a=b")
        val out = ByteArrayOutputStream()
        ApiCodec.writeSentence(out, words)
        assertEquals(words, ApiCodec.readSentence(ByteArrayInputStream(out.toByteArray())))
    }

    @Test
    fun md5ResponseMatchesReference() {
        // المرجع محسوب بـ Python hashlib: md5(b"\0" + b"secret" + bytes(range(16)))
        assertEquals(
            "00925d25da4b1ffe731237818c4e1fcd57",
            MikroTikApiClient.md5Response("secret", "000102030405060708090a0b0c0d0e0f"),
        )
    }

    @Test
    fun modernLoginAndPrint() = withRouter(
        listOf(
            listOf(listOf("!done")),
            listOf(listOf("!re", "=name=CAPJI"), listOf("!done")),
        ),
    ) { client, received ->
        client.login("admin", "secret")
        assertEquals("CAPJI", client.printAll("/system/identity").single()["name"])
        assertEquals(listOf("/login", "=name=admin", "=password=secret"), received[0])
    }

    @Test
    fun legacyLoginSendsMd5() = withRouter(
        listOf(
            listOf(listOf("!done", "=ret=000102030405060708090a0b0c0d0e0f")),
            listOf(listOf("!done")),
        ),
    ) { client, received ->
        client.login("admin", "secret")
        val expected = MikroTikApiClient.md5Response("secret", "000102030405060708090a0b0c0d0e0f")
        assertEquals(listOf("/login", "=name=admin", "=response=$expected"), received[1])
    }

    @Test
    fun trapBecomesExceptionAndConnectionSurvives() = withRouter(
        listOf(
            listOf(listOf("!trap", "=message=no such command"), listOf("!done")),
            listOf(listOf("!done", "=ret=42")),
        ),
    ) { client, _ ->
        assertThrows(MikroTikException::class.java) {
            runBlocking { client.printAll("/user-manager/user") }
        }
        assertEquals(42, client.count("/ip/hotspot/user"))
    }

    private fun withRouter(
        replies: List<List<List<String>>>,
        block: suspend (MikroTikApiClient, List<List<String>>) -> Unit,
    ) {
        val received = java.util.Collections.synchronizedList(mutableListOf<List<String>>())
        ServerSocket(0).use { server ->
            val router = thread {
                server.accept().use { socket ->
                    val input = BufferedInputStream(socket.getInputStream())
                    val output = socket.getOutputStream()
                    for (reply in replies) {
                        received.add(ApiCodec.readSentence(input))
                        reply.forEach { ApiCodec.writeSentence(output, it) }
                    }
                }
            }
            runBlocking {
                MikroTikApiClient("127.0.0.1", server.localPort).use {
                    it.connect()
                    block(it, received)
                }
            }
            router.join(5_000)
        }
    }
}
