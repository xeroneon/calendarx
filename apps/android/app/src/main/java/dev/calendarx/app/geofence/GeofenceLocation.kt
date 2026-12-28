package dev.calendarx.app.geofence

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * One-shot current-location helper for the editor's geofence picker. Uses the
 * platform LocationManager (no Google Play Services); falls back to the newest
 * last-known fix if no fresh fix arrives within [TIMEOUT_MS].
 */
object GeofenceLocation {
    private const val TIMEOUT_MS = 8_000L

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION") // requestSingleUpdate: works on minSdk 26 without GMS
    fun request(
        context: Context,
        onResult: (lat: Double, lon: Double) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!GeofencePermissions.hasFineLocation(context)) {
            onError("Location permission is needed first.")
            return
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            onError("Location is unavailable on this device.")
            return
        }
        val providers = runCatching {
            lm.getProviders(true)
        }.getOrDefault(emptyList())
        val last: Location? = providers
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        if (providers.isEmpty()) {
            if (last != null) onResult(last.latitude, last.longitude)
            else onError("Location is turned off — enable it in Android settings.")
            return
        }

        val handler = Handler(Looper.getMainLooper())
        var done = false
        lateinit var listener: LocationListener
        val finish = { loc: Location? ->
            if (!done) {
                done = true
                handler.removeCallbacksAndMessages(null)
                runCatching { lm.removeUpdates(listener) }
                if (loc != null) onResult(loc.latitude, loc.longitude)
                else onError("Couldn't get a location fix. Try again or set the geofence on the web app.")
            }
        }
        listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                finish(location)
            }

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        providers.forEach { provider ->
            runCatching {
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }
        handler.postDelayed({ finish(last) }, TIMEOUT_MS)
    }
}
