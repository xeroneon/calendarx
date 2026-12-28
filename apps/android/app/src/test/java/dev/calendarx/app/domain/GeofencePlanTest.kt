package dev.calendarx.app.domain

import dev.calendarx.app.data.api.AlarmDto
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.GeoDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.cache.CachedSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class GeofencePlanTest {
    private val now = Instant.parse("2026-12-28T12:00:00Z").toEpochMilli()

    private fun snapshot(items: List<CalendarItemDto>, occs: List<OccurrenceDto>) = CachedSnapshot(
        collections = listOf(CalendarCollectionDto(key = "/c/main/", displayName = "Main")),
        items = mapOf("/c/main/" to items),
        occurrences = mapOf("/c/main/" to occs),
        windowStart = null,
        windowEnd = null,
        lastSyncedAt = null,
    )

    private fun event(
        uid: String,
        geo: GeoDto? = GeoDto(lat = 38.3566, lon = -121.9877, radius = 150.0, title = "Target"),
        alarms: List<AlarmDto>? = listOf(AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "ARRIVE")),
        kind: String = "event",
        summary: String = "Pickup order",
        location: String? = "Target, Vacaville",
    ) = CalendarItemDto(
        uid = uid,
        kind = kind,
        summary = summary,
        location = location,
        geo = geo,
        alarms = alarms,
    )

    private fun occ(uid: String, start: String, end: String, allDay: Boolean = false) = OccurrenceDto(
        uid = uid,
        startUtc = start,
        endUtc = end,
        startLocal = start.removeSuffix("Z"),
        allDay = allDay,
    )

    @Test
    fun buildsArriveAndDepartFencesForUpcomingOccurrences() {
        val item = event(
            "e1",
            alarms = listOf(
                AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "ARRIVE"),
                AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "DEPART"),
            ),
        )
        val spec = GeofencePlan.build(
            snapshot(listOf(item), listOf(occ("e1", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"))),
            now,
        )
        assertEquals(2, spec.size)
        val arrive = spec.first { it.proximity == "ARRIVE" }
        assertEquals("e1|2026-12-28T18:00:00|ARRIVE", arrive.id)
        assertEquals("Target", arrive.place)
        assertEquals("Pickup order", arrive.summary)
        assertEquals(38.3566, arrive.lat, 0.00001)
        assertEquals(150f, arrive.radiusMeters, 0.01f)
        // window = start - 6h .. end + 6h
        assertEquals(Instant.parse("2026-12-28T12:00:00Z").toEpochMilli(), arrive.windowStartMs)
        assertEquals(Instant.parse("2026-12-29T01:00:00Z").toEpochMilli(), arrive.windowEndMs)
        assertTrue(spec.any { it.proximity == "DEPART" })
    }

    @Test
    fun skipsItemsWithoutGeoProximityOrInactiveWindow() {
        val noGeo = event("no-geo", geo = null)
        val noProx = event("no-prox", alarms = listOf(AlarmDto(action = "DISPLAY", trigger = "-PT15M")))
        val task = event("task", kind = "task")
        val tooFar = event("far")
        val past = event("past")
        val snapshot = snapshot(
            listOf(noGeo, noProx, task, tooFar, past),
            listOf(
                occ("no-geo", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"),
                occ("no-prox", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"),
                occ("task", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"),
                occ("far", "2027-01-05T18:00:00Z", "2027-01-05T19:00:00Z"),
                occ("past", "2026-12-27T10:00:00Z", "2026-12-27T11:00:00Z"),
            ),
        )
        assertTrue(GeofencePlan.build(snapshot, now).isEmpty())
    }

    @Test
    fun clampsRadiusAndFallsBackToLocationThenSummaryForPlace() {
        val wide = event("wide", geo = GeoDto(lat = 1.0, lon = 2.0, radius = 99999.0), summary = "Dinner", location = null)
        val tiny = event("tiny", geo = GeoDto(lat = 1.0, lon = 2.0, radius = 5.0), summary = "Coffee", location = null)
        val specs = GeofencePlan.build(
            snapshot(
                listOf(wide, tiny),
                listOf(
                    occ("wide", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"),
                    occ("tiny", "2026-12-28T18:00:00Z", "2026-12-28T19:00:00Z"),
                ),
            ),
            now,
        ).associateBy { it.uid }
        assertEquals(GeofencePlan.MAX_RADIUS_M, specs["wide"]!!.radiusMeters, 0.01f)
        assertEquals("Dinner", specs["wide"]!!.place)
        assertEquals(GeofencePlan.MIN_RADIUS_M, specs["tiny"]!!.radiusMeters, 0.01f)
        assertEquals("Coffee", specs["tiny"]!!.place)
    }

    @Test
    fun fireRuleMatchesDirectionAndWindow() {
        val spec = GeofenceSpec(
            id = "e1|start|ARRIVE",
            uid = "e1",
            summary = "Pickup",
            place = "Target",
            lat = 0.0,
            lon = 0.0,
            radiusMeters = 150f,
            proximity = "ARRIVE",
            windowStartMs = 1000L,
            windowEndMs = 2000L,
        )
        assertTrue(GeofencePlan.shouldFire(spec, entering = true, nowMs = 1500L))
        assertFalse(GeofencePlan.shouldFire(spec, entering = false, nowMs = 1500L))
        assertFalse(GeofencePlan.shouldFire(spec, entering = true, nowMs = 999L))
        assertFalse(GeofencePlan.shouldFire(spec, entering = true, nowMs = 2001L))

        val depart = spec.copy(proximity = "DEPART")
        assertFalse(GeofencePlan.shouldFire(depart, entering = true, nowMs = 1500L))
        assertTrue(GeofencePlan.shouldFire(depart, entering = false, nowMs = 1500L))
    }
}
