package com.capji.mikroprint

import android.app.Application
import androidx.room.Room
import com.capji.mikroprint.data.local.AppDatabase
import com.capji.mikroprint.data.local.PasswordStore
import com.capji.mikroprint.data.repository.RouterRepositoryImpl
import com.capji.mikroprint.domain.repository.RouterRepository

/** حقن يدوي بسيط للاعتماديات. */
class MikroPrintApp : Application() {
    val routerRepository: RouterRepository by lazy {
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "mikroprint.db").build()
        RouterRepositoryImpl(db.routerDao(), PasswordStore(this))
    }
}
