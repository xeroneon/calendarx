package dev.calendarx.app.auth

import android.content.Context
import android.content.SharedPreferences

/**
 * Non-secret UI state: the verified server origin, the last email typed on this device,
 * the device label shown in Settings, and the appearance preference.
 * The device token never lives here — see [TokenStore] (EncryptedSharedPreferences).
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

    fun deviceLabel(): String? = prefs.getString(KEY_LABEL, null)?.takeIf { it.isNotBlank() }

    fun saveDeviceLabel(label: String) {
        prefs.edit().putString(KEY_LABEL, label).apply()
    }

    /** "system" (default), "light" or "dark". */
    fun themeMode(): String = prefs.getString(KEY_THEME, "system") ?: "system"

    fun saveThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME, mode).apply()
    }

    /** Material You wallpaper accent for the signal colour (Android 12+); on by default. */
    fun dynamicAccent(): Boolean = prefs.getBoolean(KEY_DYNAMIC_ACCENT, true)

    fun saveDynamicAccent(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_ACCENT, enabled).apply()
    }

    private companion object {
        const val PREFS_NAME = "calendarx_prefs"
        const val KEY_ORIGIN = "server_origin"
        const val KEY_EMAIL = "account_email"
        const val KEY_LABEL = "device_label"
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC_ACCENT = "dynamic_accent"
    }
}
