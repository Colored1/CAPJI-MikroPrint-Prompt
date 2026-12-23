package com.capji.mikroprint.domain.model

enum class RouterMode(val label: String) {
    HOTSPOT("Hotspot"),
    USER_MANAGER("User Manager"),
}

data class Router(
    val id: Long = 0,
    val networkName: String,
    val host: String,
    val port: Int = 8728,
    val username: String,
    val mode: RouterMode = RouterMode.HOTSPOT,
)

/** لقطة من حالة الراوتر. القيمة null تعني أن الراوتر لم يوفرها. */
data class RouterStatus(
    val identity: String,
    val model: String,
    val version: String,
    val uptime: String,
    val cpuLoad: Int?,
    val freeMemory: Long?,
    val totalMemory: Long?,
    val activeUsers: Int?,
    val totalUsers: Int?,
    val profiles: Int?,
)
