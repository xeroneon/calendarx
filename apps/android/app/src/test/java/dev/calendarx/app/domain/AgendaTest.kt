package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AgendaTest {

    private val la = ZoneId.of("America/Los_Angeles")
    private val today = LocalDate.of(2026, 12, 15)

    private fun occurrence(
        uid: String,
        summary: String,
        startUtc: String,
        endUtc: String = startUtc,
        startLocal: String = startUtc,
        allDay: Boolean = false,
        calendarName: String = "Work",
        calendarKey: String = "work",
        calendarColor: String? = "#1A73E8",
    ) = AgendaOccurrence(
        uid = uid,
        calendarKey = calendarKey,
        calendarName = calendarName,
        calendarColor = calendarColor,
        summary = summary,
        startUtc = startUtc,
        endUtc = endUtc,
        startLocal = startLocal,
        allDay = allDay,
    )

    @Test
    fun parsesUnpaddedServerStartLocal() {
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.parseLocalDate("2026-12-15T9:0"))
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.parseLocalDate("2026-12-15"))
        assertEquals(LocalDate.of(2026, 1, 5), Agenda.parseLocalDate("2026-1-5T07:05"))
        assertNull(Agenda.parseLocalDate("not-a-date"))
        assertNull(Agenda.parseLocalDate(""))
    }

    @Test
    fun dayBoundsAreLocalMidnightInZone() {
        val (start, end) = Agenda.dayBounds(today, la)
        assertEquals(Instant.parse("2026-12-15T08:00:00Z"), start)
        assertEquals(Instant.parse("2026-12-16T08:00:00Z"), end)
        assertEquals(Duration.ofHours(24), Duration.between(start, end))
    }

    @Test
    fun dayBoundsOnDstSpringForwardCover23Hours() {
        // 2026-03-08 is the US spring-forward day in Los Angeles: local midnight PST (-8) to
        // next local midnight PDT (-7) is 23 real hours; the query window must match local days.
        val (start, end) = Agenda.dayBounds(LocalDate.of(2026, 3, 8), la)
        assertEquals(Instant.parse("2026-03-08T08:00:00Z"), start)
        assertEquals(Instant.parse("2026-03-09T07:00:00Z"), end)
        assertEquals(Duration.ofHours(23), Duration.between(start, end))
    }

    @Test
    fun groupsByLocalDayAndSortsAllDayFirstThenByStart() {
        val occurrences = listOf(
            occurrence(
                uid = "b", summary = "Standup",
                startUtc = "2026-12-15T17:00:00Z", endUtc = "2026-12-15T17:30:00Z",
                startLocal = "2026-12-15T9:0",
            ),
            occurrence(
                uid = "d", summary = "Lunch",
                startUtc = "2026-12-15T19:30:00Z", endUtc = "2026-12-15T20:00:00Z",
                startLocal = "2026-12-15T11:30",
            ),
            occurrence(
                uid = "a", summary = "Holiday party",
                startUtc = "2026-12-15T08:00:00Z", endUtc = "2026-12-16T08:00:00Z",
                startLocal = "2026-12-15", allDay = true,
            ),
            occurrence(
                uid = "c", summary = "Day off",
                startUtc = "2026-12-16T08:00:00Z", endUtc = "2026-12-17T08:00:00Z",
                startLocal = "2026-12-16", allDay = true,
            ),
        )

        val days = Agenda.groupByDay(occurrences, la, today)

        assertEquals(2, days.size)
        val first = days[0]
        assertEquals("2026-12-15", first.date)
        assertEquals("Today", first.label)
        assertEquals(listOf("Holiday party", "Standup", "Lunch"), first.rows.map { it.summary })
        assertEquals(listOf("All day", "09:00 – 09:30", "11:30 – 12:00"), first.rows.map { it.timeLabel })
        assertTrue(first.rows[0].allDay)
        assertEquals("Work", first.rows[0].calendarName)
        assertEquals("#1A73E8", first.rows[0].calendarColor)

        val second = days[1]
        assertEquals("2026-12-16", second.date)
        assertEquals("Tomorrow", second.label)
        assertEquals(listOf("Day off"), second.rows.map { it.summary })
    }

    @Test
    fun timedOccurrenceUsesLocalDayOfStartUtc() {
        // 02:00Z on Dec 16 is 18:00 on Dec 15 in Los Angeles.
        val timed = occurrence(
            uid = "t", summary = "Evening",
            startUtc = "2026-12-16T02:00:00Z", endUtc = "2026-12-16T03:00:00Z",
            startLocal = "2026-12-16T2:0",
        )
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.occurrenceDate(timed, la))
        assertEquals("18:00 – 19:00", Agenda.timeLabel(timed, la))
    }

    @Test
    fun allDayUsesStartLocalDateEvenWhenUtcFallsOnAnotherDay() {
        val allDay = occurrence(
            uid = "a", summary = "Holiday",
            startUtc = "2026-12-15T23:00:00Z", endUtc = "2026-12-16T23:00:00Z",
            startLocal = "2026-12-16", allDay = true,
        )
        assertEquals(LocalDate.of(2026, 12, 16), Agenda.occurrenceDate(allDay, la))
        assertEquals("All day", Agenda.timeLabel(allDay, la))
    }

    @Test
    fun missingSummaryFallsBackToUntitled() {
        val rows = Agenda.groupByDay(
            listOf(
                occurrence(
                    uid = "x", summary = "   ",
                    startUtc = "2026-12-15T17:00:00Z", endUtc = "2026-12-15T17:30:00Z",
                    startLocal = "2026-12-15T9:0",
                )
            ),
            la,
            today,
        )
        assertEquals(listOf("(untitled)"), rows.single().rows.map { it.summary })
    }

    @Test
    fun dayLabelsCoverTodayTomorrowAndDate() {
        assertEquals("Today", Agenda.dayLabel(LocalDate.of(2026, 12, 15), today))
        assertEquals("Tomorrow", Agenda.dayLabel(LocalDate.of(2026, 12, 16), today))
        assertEquals("Yesterday", Agenda.dayLabel(LocalDate.of(2026, 12, 14), today))
        assertEquals("Thu, Dec 17", Agenda.dayLabel(LocalDate.of(2026, 12, 17), today))
    }

    @Test
    fun malformedTimestampsDoNotCrashGrouping() {
        val broken = occurrence(
            uid = "bad", summary = "Broken time",
            startUtc = "not-a-time", endUtc = "", startLocal = "2026-12-15",
        )
        assertEquals(LocalDate.of(2026, 12, 15), Agenda.occurrenceDate(broken, la))
        assertEquals("", Agenda.timeLabel(broken, la))
        assertEquals(1, Agenda.groupByDay(listOf(broken), la, today).size)
    }
}
