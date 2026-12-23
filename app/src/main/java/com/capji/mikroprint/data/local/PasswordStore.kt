package com.capji.mikroprint.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class PasswordStore(context: Context) {
    private val prefs by lazy {
        val key = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "router_secrets",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun get(routerId: Long): String = prefs.getString("router_$routerId", "").orEmpty()

    fun put(routerId: Long, password: String) {
        prefs.edit().putString("router_$routerId", password).apply()
    }

    fun remove(routerId: Long) {
        prefs.edit().remove("router_$routerId").apply()
    }
}
