package dev.calendarx.app.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.util.Log
import dev.calendarx.app.domain.GeofencePlan
import dev.calendarx.app.domain.GeofenceSpec
import dev.calendarx.app.push.ReminderNotifications

/**
 * Receives proximity crossings from the platform location service and posts the
 * arrival/departure reminder (once per occurrence, only inside its window).
 */
class GeofenceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GeofenceManager.ACTION_GEOFENCE) return
        val id = intent.getStringExtra(GeofenceManager.EXTRA_ID) ?: return
        val proximity = intent.getStringExtra(GeofenceManager.EXTRA_PROXIMITY) ?: return
        val uid = intent.getStringExtra(GeofenceManager.EXTRA_UID)
        val summary = intent.getStringExtra(GeofenceManager.EXTRA_SUMMARY) ?: "(untitled)"
        val place = intent.getStringExtra(GeofenceManager.EXTRA_PLACE) ?: "a saved place"
        val start = intent.getLongExtra(GeofenceManager.EXTRA_WINDOW_START, 0L)
        val end = intent.getLongExtra(GeofenceManager.EXTRA_WINDOW_END, 0L)
        val entering = intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, true)
        val now = System.currentTimeMillis()

        val spec = GeofenceSpec(
            id = id,
            uid = uid.orEmpty(),
            summary = summary,
            place = place,
            lat = 0.0,
            lon = 0.0,
            radiusMeters = 0f,
            proximity = proximity,
            windowStartMs = start,
            windowEndMs = end,
        )
        if (!GeofencePlan.shouldFire(spec, entering, now)) return
        if (!GeofencePermissions.hasFineLocation(context)) {
            Log.i(TAG, "dropping geofence fire: no location permission")
            return
        }
        if (GeofenceStore.isFired(context, id)) return
        GeofenceStore.markFired(context, id)

        val title = if (proximity == "ARRIVE") "Arriving at $place" else "Leaving $place"
        val body = if (proximity == "ARRIVE") summary else "$summary — leaving $place"
        ReminderNotifications.showGeofence(context, uid, title, body, id)
    }

    companion object {
        private const val TAG = "GeofenceReceiver"
    }
}
