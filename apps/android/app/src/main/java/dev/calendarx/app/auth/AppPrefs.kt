package dev.calendarx.app.auth

import android.content.Context
import android.content.SharedPreferences

/**
 * Non-secret UI state: the verified server origin and the last email typed on this device.
 * The session token never lives here — see [TokenStore] (EncryptedSharedPreferences).
 */
class AppPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun origin(): String? = prefs.getString(KEY_ORIGIN, null)?.takeIf { it.isNotBlank() }

    fun saveOrigin(origin: String) {
        prefs.edit().putString(KEY_ORIGIN, origin).apply()
    }

    fun email(): String? = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

    fun saveEmail(email: String) {
        prefs.edit().putString(KEY_EMAIL, email).apply()
    }

    fun clearEmail() {
        prefs.edit().remove(KEY_EMAIL).apply()
    }

    private companion object {
        const val PREFS_NAME = "calendarx_prefs"
        const val KEY_ORIGIN = "server_origin"
        const val KEY_EMAIL = "account_email"
    }
}
