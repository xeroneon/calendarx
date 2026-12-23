package dev.calendarx.app.push

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistent UnifiedPush facts: the distributor/endpoint the connector gave us,
 * whether the user turned reminders on, and which endpoint was last accepted by
 * `/api/v1/push/subscription`. Non-secret — the auth token stays in [TokenStore].
 */
class PushStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(): PushLocalState = PushLocalState(
        endpoint = prefs.getString(KEY_ENDPOINT, null)?.takeIf { it.isNotBlank() },
        distributor = prefs.getString(KEY_DISTRIBUTOR, null)?.takeIf { it.isNotBlank() },
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        registeredEndpoint = prefs.getString(KEY_REGISTERED, null)?.takeIf { it.isNotBlank() },
        registering = prefs.getBoolean(KEY_REGISTERING, false),
        failed = prefs.getBoolean(KEY_FAILED, false),
    )

    fun setEndpoint(endpoint: String?) = edit { if (endpoint.isNullOrBlank()) remove(KEY_ENDPOINT) else putString(KEY_ENDPOINT, endpoint) }
    fun setDistributor(distributor: String?) = edit { if (distributor.isNullOrBlank()) remove(KEY_DISTRIBUTOR) else putString(KEY_DISTRIBUTOR, distributor) }
    fun setEnabled(enabled: Boolean) = edit { putBoolean(KEY_ENABLED, enabled) }
    fun setRegisteredEndpoint(endpoint: String?) = edit { if (endpoint.isNullOrBlank()) remove(KEY_REGISTERED) else putString(KEY_REGISTERED, endpoint) }
    fun setRegistering(registering: Boolean) = edit { putBoolean(KEY_REGISTERING, registering) }
    fun setFailed(failed: Boolean) = edit { putBoolean(KEY_FAILED, failed) }

    private inline fun edit(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
    }

    companion object {
        const val PREFS = "calendarx_push"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_DISTRIBUTOR = "distributor"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_REGISTERED = "registered_endpoint"
        private const val KEY_REGISTERING = "registering"
        private const val KEY_FAILED = "failed"
    }
}
