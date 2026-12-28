package dev.calendarx.app.geofence

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.GeofencePlan
import dev.calendarx.app.domain.GeofenceSpec

/**
 * Registers the active geofence plan with the platform location service using
 * `LocationManager.addProximityAlert` — pure AOSP, no Google Play Services.
 *
 * Alerts are explicit broadcasts to [GeofenceReceiver]. Registration is
 * idempotent: every [sync]/[restore] cancels the previously registered ids and
 * re-adds the current plan (re-registration is also what brings alerts back
 * after a reboot, when elapsedRealtime resets and alerts are dropped).
 */
object GeofenceManager {
    private const val TAG = "GeofenceManager"
    const val ACTION_GEOFENCE = "dev.calendarx.app.action.GEOFENCE"

    const val EXTRA_ID = "geofence_id"
    const val EXTRA_UID = "geofence_uid"
    const val EXTRA_SUMMARY = "geofence_summary"
    const val EXTRA_PLACE = "geofence_place"
    const val EXTRA_PROXIMITY = "geofence_proximity"
    const val EXTRA_WINDOW_START = "geofence_window_start"
    const val EXTRA_WINDOW_END = "geofence_window_end"

    /** Recompute the plan from the synced snapshot and register it. */
    fun sync(context: Context, snapshot: CachedSnapshot?, nowMs: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val desired = GeofencePlan.build(snapshot, nowMs)
        val previous = GeofenceStore.specs(app)
        val desiredIds = desired.map { it.id }.toSet()
        val unchanged = previous == desired &&
            GeofencePermissions.hasFineLocation(app) &&
            GeofenceStore.registeredIds(app) == desiredIds
        GeofenceStore.setSpecs(app, desired)
        if (unchanged) return
        apply(app, desired, nowMs)
    }

    /** Re-register persisted specs (after boot / package replace). */
    fun restore(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val specs = GeofenceStore.specs(app).filter { it.windowEndMs > nowMs }
        apply(app, specs, nowMs)
    }

    @Suppress("DEPRECATION") // LocationManager.addProximityAlert: no-GMS geofencing
    private fun apply(context: Context, specs: List<GeofenceSpec>, nowMs: Long) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (lm == null) return

        // Cancel everything previously registered (ids are deterministic → rebuild intent).
        for (id in GeofenceStore.registeredIds(context)) {
            val pi = cancelIntent(context, id) ?: continue
            runCatching { lm.removeProximityAlert(pi) }
        }
        GeofenceStore.setRegisteredIds(context, emptySet())

        if (!GeofencePermissions.hasFineLocation(context)) {
            Log.i(TAG, "location permission missing; ${specs.size} geofence(s) waiting")
            return
        }

        val registered = mutableSetOf<String>()
        val elapsed = SystemClock.elapsedRealtime()
        for (spec in specs) {
            val remaining = spec.windowEndMs - nowMs
            if (remaining <= 0) continue
            val expiration = elapsed + remaining
            val pi = fireIntent(context, spec)
            val ok: Boolean = runCatching {
                lm.addProximityAlert(spec.lat, spec.lon, spec.radiusMeters, expiration, pi)
                true
            }.getOrElse {
                Log.w(TAG, "addProximityAlert failed for ${spec.id}: ${it.message}")
                false
            }
            if (ok) registered += spec.id
        }
        GeofenceStore.setRegisteredIds(context, registered)
        Log.i(TAG, "registered ${registered.size}/${specs.size} geofences")
    }

    private fun baseIntent(context: Context): Intent =
        Intent(context, GeofenceReceiver::class.java).setAction(ACTION_GEOFENCE)

    /**
     * `LocationManager.addProximityAlert` requires a *mutable* PendingIntent on
     * Android 12+ (the system fills in `KEY_PROXIMITY_ENTERING`); an immutable
     * one silently fails registration with "pending intent must be mutable".
     */
    private fun mutabilityFlag(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

    private fun fireIntent(context: Context, spec: GeofenceSpec): PendingIntent {
        val intent = baseIntent(context).apply {
            putExtra(EXTRA_ID, spec.id)
            putExtra(EXTRA_UID, spec.uid)
            putExtra(EXTRA_SUMMARY, spec.summary)
            putExtra(EXTRA_PLACE, spec.place)
            putExtra(EXTRA_PROXIMITY, spec.proximity)
            putExtra(EXTRA_WINDOW_START, spec.windowStartMs)
            putExtra(EXTRA_WINDOW_END, spec.windowEndMs)
        }
        return PendingIntent.getBroadcast(
            context,
            spec.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutabilityFlag(),
        )
    }

    private fun cancelIntent(context: Context, id: String): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            baseIntent(context),
            PendingIntent.FLAG_NO_CREATE or mutabilityFlag(),
        )
}
