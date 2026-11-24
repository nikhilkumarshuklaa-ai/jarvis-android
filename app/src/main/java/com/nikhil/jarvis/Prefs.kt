package com.nikhil.jarvis

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Saari settings aur API keys encrypted storage mein rehti hain. */
object Prefs {
    @Volatile private var sp: SharedPreferences? = null

    private fun s(c: Context): SharedPreferences = sp ?: synchronized(this) {
        sp ?: run {
            val ctx = c.applicationContext
            val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(
                ctx, "jarvis_secure", key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            ).also { sp = it }
        }
    }

    fun get(c: Context, k: String): String = s(c).getString(k, "") ?: ""
    fun set(c: Context, k: String, v: String) { s(c).edit().putString(k, v).apply() }
}
