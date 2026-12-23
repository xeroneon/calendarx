package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SpanGeometryTest {
    private val la = ZoneId.of("America/Los_Angeles")

    private fun occ(
        uid: String,
        startUtc: String,
        endUtc: String,
        startLocal: String = "2026-12-22T9:0",
        allDay: Boolean = false,
    ) = AgendaOccurrence(
        uid = uid,
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = "#4F46E5",
        summary = "Event $uid",
        startUtc = startUtc,
        endUtc = endUtc,
        startLocal = startLocal,
        allDay = allDay,
    )

    @Test
    fun dayHeightMatchesHourGeometry() {
        assertEquals(26f, SpanModel.heightFor(30, SpanModel.DAY_HOUR_DP), 0.001f)
        assertEquals(78f, SpanModel.heightFor(90, SpanModel.DAY_HOUR_DP), 0.001f)
    }

    @Test
    fun daySpanFloorsAt32DpAndWeekFloorsAtOneReadableTitleLine() {
        assertEquals(26f, SpanModel.heightFor(30, 52), 0.001f)
        assertEquals(32f, SpanModel.drawnHeightFor(30, 52, 32), 0.001f)
        assertEquals(32f, SpanModel.drawnHeightFor(15, 52, 32), 0.001f)
        assertEquals(78f, SpanModel.drawnHeightFor(90, 52, 32), 0.001f)
        assertEquals(22f, SpanModel.heightFor(30, SpanModel.WEEK_HOUR_DP), 0.001f)
        assertEquals(22f, SpanModel.weekDrawnHeightFor(30), 0.001f)
        // A 15-min Week span is 11 dp raw; the floor keeps one title line on screen.
        assertEquals(16f, SpanModel.weekDrawnHeightFor(15), 0.001f)
        assertEquals(44f, SpanModel.weekDrawnHeightFor(60), 0.001f)
        assertTrue(SpanModel.WEEK_MIN_SPAN_DP >= SpanModel.WEEK_TITLE_MIN_HEIGHT_DP)
    }

    @Test
    fun topForUsesOriginMinutesAndHourHeight() {
        assertEquals(338f, SpanModel.topFor(14 * 60, 450, 52), 0.001f)
        assertEquals(0f, SpanModel.topFor(450, 450, 52), 0.001f)
        assertEquals(0f, SpanModel.topFor(420, 420, 44), 0.001f)
    }

    @Test
    fun spanTopMatchesGridLineForSameClockTime() {
        // Regression: 09:00 in Week was placed on the 02:00 rule because spans used
        // origin-relative topFor while the grid/labels used absolute hour * hourDp.
        val weekTop = SpanModel.contentTopFor(9 * 60, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP)
        assertEquals(9 * 44f, weekTop, 0.001f)
        assertEquals(SpanModel.gridLineTopFor(9, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP), weekTop, 0.001f)
        assertNotEquals(SpanModel.gridLineTopFor(2, SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.WEEK_HOUR_DP), weekTop)

        for (origin in listOf(SpanModel.WEEK_ORIGIN_MINUTES, SpanModel.DAY_ORIGIN_MINUTES)) {
            val hourDp = if (origin == SpanModel.WEEK_ORIGIN_MINUTES) SpanModel.WEEK_HOUR_DP else SpanModel.DAY_HOUR_DP
            for (hour in 0 until 24) {
                val line = SpanModel.gridLineTopFor(hour, origin, hourDp)
                assertEquals(hour * hourDp.toFloat(), line, 0.001f)
                assertEquals(
                    SpanModel.contentTopFor(SpanModel.minutesOfDay(hour, 0), origin, hourDp),
                    line,
                    0.001f,
                )
                assertEquals(
                    line + hourDp / 2f,
                    SpanModel.contentTopFor(SpanModel.minutesOfDay(hour, 30), origin, hourDp),
                    0.001f,
                )
            }
            // The initial scroll offset puts the origin minute at the top of the content.
            assertEquals(
                SpanModel.contentTopFor(origin, origin, hourDp),
                SpanModel.originOffsetFor(origin, hourDp),
                0.001f,
            )
        }
    }

    @Test
    fun weekSpansUseDeviceZoneForTimedOccurrences() {
        // 17:00Z is 09:00 in Los Angeles (PST) and 17:00 in UTC.
        val event = occ(
            uid = "zone",
            startUtc = "2026-12-22T17:00:00Z",
            endUtc = "2026-12-22T18:00:00Z",
            startLocal = "2026-12-22T9:0",
        )
        val inLa = SpanModel.weekSpans(listOf(event), la).single()
        assertEquals(9 * 60, inLa.startMinute)
        assertEquals(10 * 60, inLa.endMinute)
        val inUtc = SpanModel.weekSpans(listOf(event), ZoneId.of("UTC")).single()
        assertEquals(17 * 60, inUtc.startMinute)
        assertEquals(18 * 60, inUtc.endMinute)
    }

    @Test
    fun weekSpansAssignLanesToOverlappingEventsAndSkipAllDay() {
        val first = occ("a", "2026-12-22T17:00:00Z", "2026-12-22T18:00:00Z")
        val second = occ("b", "2026-12-22T17:30:00Z", "2026-12-22T18:30:00Z")
        val allDay = occ(
            "holiday", "2026-12-22T08:00:00Z", "2026-12-23T08:00:00Z",
            startLocal = "2026-12-22", allDay = true,
        )
        val spans = SpanModel.weekSpans(listOf(second, allDay, first), la)
        assertEquals(listOf("a", "b"), spans.map { it.occurrence.uid })
        assertEquals(listOf(0, 1), spans.map { it.lane })
        assertTrue(spans.all { it.lanes == 2 })
        assertEquals(9 * 60, spans[0].startMinute)
        assertEquals(10 * 60 + 30, spans[1].endMinute)
    }

    @Test
    fun snapRoundsToNearestQuarterHour() {
        assertEquals(0, SpanModel.snapTo15(0))
        assertEquals(0, SpanModel.snapTo15(7))
        assertEquals(15, SpanModel.snapTo15(8))
        assertEquals(840, SpanModel.snapTo15(840))
        assertEquals(840, SpanModel.snapTo15(845))
        assertEquals(855, SpanModel.snapTo15(848))
        assertEquals(1410, SpanModel.snapTo15(1410))
        assertEquals(1425, SpanModel.snapTo15(1439))
    }

    @Test
    fun tapCreateRangeIsThirtyMinutesFromSnappedStart() {
        val range = SpanModel.tapCreateRange(14 * 60 + 7)
        assertEquals(14 * 60, range.startMinute)
        assertEquals(14 * 60 + 30, range.endMinute)
        val late = SpanModel.tapCreateRange(23 * 60 + 55)
        assertEquals(23 * 60 + 45, late.startMinute)
        assertEquals(1440, late.endMinute)
    }

    @Test
    fun twoOverlappingSpansShareWidth() {
        val result = SpanModel.stackSpans(
            listOf(
                TimeSpan("a", 540, 630),
                TimeSpan("b", 570, 660),
            )
        ).associateBy { it.id }
        assertEquals(0, result.getValue("a").lane)
        assertEquals(1, result.getValue("b").lane)
        assertEquals(2, result.getValue("a").lanes)
        assertEquals(2, result.getValue("b").lanes)
    }

    @Test
    fun touchingSpansDoNotOverlap() {
        val result = SpanModel.stackSpans(
            listOf(
                TimeSpan("a", 540, 600),
                TimeSpan("b", 600, 660),
            )
        ).associateBy { it.id }
        assertEquals(0, result.getValue("a").lane)
        assertEquals(0, result.getValue("b").lane)
        assertEquals(1, result.getValue("a").lanes)
        assertEquals(1, result.getValue("b").lanes)
    }

    @Test
    fun threeWayClusterAssignsThreeLanes() {
        val result = SpanModel.stackSpans(
            listOf(
                TimeSpan("a", 540, 660),
                TimeSpan("b", 570, 690),
                TimeSpan("c", 600, 720),
            )
        ).associateBy { it.id }
        assertEquals(setOf(0, 1, 2), setOf(result.getValue("a").lane, result.getValue("b").lane, result.getValue("c").lane))
        assertTrue(result.values.all { it.lanes == 3 })
    }

    @Test
    fun crossingMidnightSplitsIntoDaySegments() {
        // 23:00 local Dec 22 to 01:00 Dec 23 in Los Angeles = 07:00Z Dec 23 to 09:00Z Dec 23.
        val crossing = occ(
            uid = "night",
            startUtc = "2026-12-23T07:00:00Z",
            endUtc = "2026-12-23T09:00:00Z",
            startLocal = "2026-12-22T23:0",
        )
        val day1 = SpanModel.daySpans(listOf(crossing), LocalDate.of(2026, 12, 22), la).single()
        assertEquals(23 * 60, day1.startMinute)
        assertEquals(1440, day1.endMinute)
        assertTrue(day1.continuesAfterDay)
        assertFalse(day1.startsBeforeDay)

        val day2 = SpanModel.daySpans(listOf(crossing), LocalDate.of(2026, 12, 23), la).single()
        assertEquals(0, day2.startMinute)
        assertEquals(60, day2.endMinute)
        assertTrue(day2.startsBeforeDay)
    }

    @Test
    fun allDayOccurrencesAreExcludedFromDaySpans() {
        val allDay = occ(
            uid = "holiday",
            startUtc = "2026-12-22T08:00:00Z",
            endUtc = "2026-12-23T08:00:00Z",
            startLocal = "2026-12-22",
            allDay = true,
        )
        assertTrue(SpanModel.daySpans(listOf(allDay), LocalDate.of(2026, 12, 22), la).isEmpty())
    }
}
