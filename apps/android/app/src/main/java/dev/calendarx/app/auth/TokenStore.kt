package dev.calendarx.app.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Encrypted storage for the P0 session token (same EncryptedSharedPreferences pattern as the
 * Capacitor shell's InstanceStore: AES-256 master key in the Android Keystore).
 * The token is the only secret the app holds on-device; CalDAV credentials never reach it.
 */
class TokenStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    /** Null when no token is stored or the keystore entry cannot be read. */
    fun readToken(): String? = runCatching {
        prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun clear() {
        runCatching { prefs.edit().remove(KEY_TOKEN).apply() }
    }

    private companion object {
        const val PREFS_NAME = "calendarx_secure"
        const val KEY_TOKEN = "session_token"
    }
}
