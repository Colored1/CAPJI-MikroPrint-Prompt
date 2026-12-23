package com.capji.mikroprint.domain.repository

import com.capji.mikroprint.domain.model.Router
import com.capji.mikroprint.domain.model.RouterStatus
import kotlinx.coroutines.flow.Flow

interface RouterRepository {
    val routers: Flow<List<Router>>

    /** كلمة المرور null تعني إبقاء المحفوظة. */
    suspend fun save(router: Router, password: String?): Long

    suspend fun delete(router: Router)

    /** يتصل بالراوتر ويقرأ حالته. كلمة المرور null تعني استخدام المحفوظة. */
    suspend fun fetchStatus(router: Router, password: String? = null): RouterStatus
}
