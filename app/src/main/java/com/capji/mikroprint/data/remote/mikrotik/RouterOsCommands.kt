package com.capji.mikroprint.data.remote.mikrotik

/** أوامر RouterOS الجاهزة فوق العميل الأساسي. */

suspend fun MikroTikApiClient.printAll(path: String): List<Map<String, String>> =
    execute("$path/print").rows

suspend fun MikroTikApiClient.count(path: String): Int =
    execute("$path/print", mapOf("count-only" to "")).done["ret"]?.toIntOrNull() ?: 0

/** مسار User Manager يختلف بين v6 و v7. */
fun userManagerPath(majorVersion: Int): String =
    if (majorVersion >= 7) "/user-manager" else "/tool/user-manager"

suspend fun MikroTikApiClient.addHotspotUser(
    name: String,
    password: String,
    profile: String,
    limitUptime: String? = null,
    limitBytesTotal: Long? = null,
    comment: String? = null,
) {
    val args = buildMap {
        put("name", name)
        put("password", password)
        put("profile", profile)
        limitUptime?.let { put("limit-uptime", it) }
        limitBytesTotal?.let { put("limit-bytes-total", it.toString()) }
        comment?.let { put("comment", it) }
    }
    execute("/ip/hotspot/user/add", args)
}

/** إضافة مستخدم في User Manager وربطه بالباقة. customer خاص بـ v6 فقط. */
suspend fun MikroTikApiClient.addUserManagerUser(
    majorVersion: Int,
    name: String,
    password: String,
    profile: String,
    customer: String = "admin",
) {
    val base = userManagerPath(majorVersion)
    if (majorVersion >= 7) {
        execute("$base/user/add", mapOf("name" to name, "password" to password))
        execute("$base/user-profile/add", mapOf("user" to name, "profile" to profile))
    } else {
        execute(
            "$base/user/add",
            mapOf("customer" to customer, "username" to name, "password" to password),
        )
        execute(
            "$base/user/create-and-activate-profile",
            mapOf("numbers" to name, "customer" to customer, "profile" to profile),
        )
    }
}
