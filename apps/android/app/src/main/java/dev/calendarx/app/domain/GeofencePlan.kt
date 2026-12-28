package dev.calendarx.app.domain

import dev.calendarx.app.data.cache.CachedSnapshot
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * One geofence to register with the OS: an event occurrence that carries a
 * structured location (`geo`) and an RFC 9074 PROXIMITY alarm (ARRIVE/DEPART).
 *
 * Pure data + selection logic so the fence plan is JVM-testable and can be
 * persisted (SharedPreferences) for re-registration after reboot.
 */
@Serializable
data class GeofenceSpec(
    /** Stable key: uid|occurrenceStartLocal|PROXIMITY (also the dedupe key). */
    val id: String,
    val uid: String,
    val summary: String,
    val place: String,
    val lat: Double,
    val lon: Double,
    val radiusMeters: Float,
    /** "ARRIVE" or "DEPART". */
    val proximity: String,
    /** Earliest/latest epoch-ms the proximity crossing may fire. */
    val windowStartMs: Long,
    val windowEndMs: Long,
)

object GeofencePlan {
    /** Active window around an occurrence: 6 h before start through 6 h after end. */
    const val LEAD_MS = 6 * 60 * 60 * 1000L
    /** Only register fences whose active window starts within the next 72 h. */
    const val HORIZON_MS = 72 * 60 * 60 * 1000L
    const val DEFAULT_RADIUS_M = 150f
    const val MIN_RADIUS_M = 50f
    const val MAX_RADIUS_M = 5000f
    /** Keep well under the platform geofence ceilings. */
    const val MAX_FENCES = 80

    fun build(snapshot: CachedSnapshot?, nowMs: Long): List<GeofenceSpec> {
        if (snapshot == null) return emptyList()
        val out = ArrayList<GeofenceSpec>()
        for ((key, occs) in snapshot.occurrences) {
            val items = snapshot.items[key].orEmpty().associateBy { it.uid }
            for (occ in occs) {
                val item = items[occ.uid] ?: continue
                if (item.kind == "task") continue
                val geo = item.geo ?: continue
                val proximities = item.alarms.orEmpty()
                    .mapNotNull { it.proximity?.uppercase() }
                    .filter { it == "ARRIVE" || it == "DEPART" }
                    .distinct()
                if (proximities.isEmpty()) continue
                val startMs = parseEpochMs(occ.startUtc) ?: continue
                val endMs = parseEpochMs(occ.endUtc) ?: (startMs + 60 * 60 * 1000L)
                val windowStart = startMs - LEAD_MS
                val windowEnd = maxOf(endMs, startMs) + LEAD_MS
                if (windowEnd <= nowMs) continue
                if (windowStart > nowMs + HORIZON_MS) continue
                val radius = (geo.radius?.toFloat() ?: DEFAULT_RADIUS_M)
                    .coerceIn(MIN_RADIUS_M, MAX_RADIUS_M)
                val place = geo.title?.takeIf { it.isNotBlank() }
                    ?: geo.address?.takeIf { it.isNotBlank() }
                    ?: item.location?.takeIf { it.isNotBlank() }
                    ?: item.summary?.takeIf { it.isNotBlank() }
                    ?: "location"
                val summary = item.summary?.takeIf { it.isNotBlank() } ?: "(untitled)"
                for (proximity in proximities) {
                    out += GeofenceSpec(
                        id = "${occ.uid}|${occ.startLocal}|$proximity",
                        uid = occ.uid,
                        summary = summary,
                        place = place,
                        lat = geo.lat,
                        lon = geo.lon,
                        radiusMeters = radius,
                        proximity = proximity,
                        windowStartMs = windowStart,
                        windowEndMs = windowEnd,
                    )
                }
            }
        }
        return out.sortedBy { it.windowStartMs }.take(MAX_FENCES)
    }

    fun parseEpochMs(iso: String): Long? =
        runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()

    /** Should this fence notification fire for a crossing direction at [nowMs]? */
    fun shouldFire(spec: GeofenceSpec, entering: Boolean, nowMs: Long): Boolean {
        if (nowMs < spec.windowStartMs || nowMs > spec.windowEndMs) return false
        return when (spec.proximity) {
            "ARRIVE" -> entering
            "DEPART" -> !entering
            else -> false
        }
    }
}
