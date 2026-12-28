package dev.calendarx.app.geofence

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.core.content.ContextCompat
import dev.calendarx.app.domain.GeofenceSpec
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Persistent geofence state: desired specs, currently registered ids, fired dedupe keys. */
object GeofenceStore {
    private const val PREFS = "calendarx_geofences"
    private const val KEY_SPECS = "specs"
    private const val KEY_REGISTERED = "registered"
    private const val KEY_FIRED = "fired"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun specs(context: Context): List<GeofenceSpec> {
        val raw = prefs(context).getString(KEY_SPECS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(GeofenceSpec.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun setSpecs(context: Context, specs: List<GeofenceSpec>) {
        val raw = json.encodeToString(ListSerializer(GeofenceSpec.serializer()), specs)
        prefs(context).edit().putString(KEY_SPECS, raw).apply()
    }

    fun registeredIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_REGISTERED, emptySet()).orEmpty().toSet()

    fun setRegisteredIds(context: Context, ids: Set<String>) {
        prefs(context).edit().putStringSet(KEY_REGISTERED, ids).apply()
    }

    fun firedIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_FIRED, emptySet()).orEmpty().toSet()

    fun isFired(context: Context, id: String): Boolean = id in firedIds(context)

    fun markFired(context: Context, id: String) {
        // Keep the list bounded; fences only live a few days.
        val current = firedIds(context)
        val next = (current + id).toList().takeLast(300).toSet()
        prefs(context).edit().putStringSet(KEY_FIRED, next).apply()
    }
}

/** Runtime location + notification permission probes for geofenced reminders. */
object GeofencePermissions {
    /** Precise location — required by platform proximity alerts and location fixes. */
    fun hasFineLocation(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** True when the OS lets the app receive location in the background (Android 10+). */
    fun hasBackgroundLocation(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    /** Open this app's Android settings page (background-location grant lives there). */
    fun openAppSettings(context: Context) {
        runCatching {
            val intent = Intent(
                AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
        }
    }
}
