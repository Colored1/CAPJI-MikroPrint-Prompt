package com.capji.mikroprint.data.repository

import com.capji.mikroprint.data.local.PasswordStore
import com.capji.mikroprint.data.local.RouterDao
import com.capji.mikroprint.data.local.RouterEntity
import com.capji.mikroprint.data.remote.mikrotik.MikroTikApiClient
import com.capji.mikroprint.data.remote.mikrotik.MikroTikException
import com.capji.mikroprint.data.remote.mikrotik.count
import com.capji.mikroprint.data.remote.mikrotik.printAll
import com.capji.mikroprint.data.remote.mikrotik.userManagerPath
import com.capji.mikroprint.domain.model.Router
import com.capji.mikroprint.domain.model.RouterMode
import com.capji.mikroprint.domain.model.RouterStatus
import com.capji.mikroprint.domain.repository.RouterRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RouterRepositoryImpl(
    private val dao: RouterDao,
    private val passwords: PasswordStore,
) : RouterRepository {

    override val routers: Flow<List<Router>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(router: Router, password: String?): Long = withContext(Dispatchers.IO) {
        val rowId = dao.upsert(router.toEntity())
        val id = if (router.id == 0L) rowId else router.id
        password?.let { passwords.put(id, it) }
        id
    }

    override suspend fun delete(router: Router) = withContext(Dispatchers.IO) {
        dao.delete(router.toEntity())
        passwords.remove(router.id)
    }

    override suspend fun fetchStatus(router: Router, password: String?): RouterStatus {
        val secret = password ?: withContext(Dispatchers.IO) { passwords.get(router.id) }
        MikroTikApiClient(router.host, router.port).use { client ->
            client.connect()
            client.login(router.username, secret)

            val identity = client.printAll("/system/identity").firstOrNull()?.get("name").orEmpty()
            val resource = client.printAll("/system/resource").firstOrNull().orEmpty()
            // أجهزة CHR وx86 لا تملك routerboard
            val board = optional { client.printAll("/system/routerboard").firstOrNull()?.get("model") }
            val version = resource["version"].orEmpty()
            val major = version.substringBefore('.').toIntOrNull() ?: 7

            val hotspot = router.mode == RouterMode.HOTSPOT
            val base = userManagerPath(major)
            return RouterStatus(
                identity = identity,
                model = board ?: resource["board-name"].orEmpty(),
                version = version,
                uptime = resource["uptime"].orEmpty(),
                cpuLoad = resource["cpu-load"]?.toIntOrNull(),
                freeMemory = resource["free-memory"]?.toLongOrNull(),
                totalMemory = resource["total-memory"]?.toLongOrNull(),
                activeUsers = optional {
                    client.count(if (hotspot) "/ip/hotspot/active" else "$base/session")
                },
                totalUsers = optional {
                    client.count(if (hotspot) "/ip/hotspot/user" else "$base/user")
                },
                profiles = optional {
                    client.count(if (hotspot) "/ip/hotspot/user/profile" else "$base/profile")
                },
            )
        }
    }

    /** خدمة غير مثبتة أو بلا صلاحية ترجع null بدل إفشال الاتصال كله. */
    private inline fun <T> optional(block: () -> T): T? = try {
        block()
    } catch (e: MikroTikException) {
        if (e.fatal) throw e
        null
    }

    private fun RouterEntity.toDomain() = Router(
        id, networkName, host, port, username,
        RouterMode.entries.firstOrNull { it.name == mode } ?: RouterMode.HOTSPOT,
    )

    private fun Router.toEntity() = RouterEntity(id, networkName, host, port, username, mode.name)
}
