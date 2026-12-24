package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class AgendaDaySwitcherTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun selectedSegmentRelativeToToday() {
        assertEquals(1, DayAgenda.selectedSegment(today.minusDays(1), today))
        assertEquals(2, DayAgenda.selectedSegment(today, today))
        assertEquals(3, DayAgenda.selectedSegment(today.plusDays(1), today))
        assertEquals(4, DayAgenda.selectedSegment(LocalDate.of(2026, 12, 26), today))
        assertEquals(4, DayAgenda.selectedSegment(LocalDate.of(2027, 2, 6), today))
        assertEquals(4, DayAgenda.selectedSegment(LocalDate.of(2026, 12, 20), today))
    }

    @Test
    fun pillDateLabelUsesShortWeekdayDayMonth() {
        assertEquals("Tue 22 Dec", DayAgenda.dayDateLabel(LocalDate.of(2026, 12, 22), Locale.US))
        assertEquals("Sat 6 Feb", DayAgenda.dayDateLabel(LocalDate.of(2027, 2, 6), Locale.US))
        assertEquals("Mon 11 Jan", DayAgenda.dayDateLabel(LocalDate.of(2027, 1, 11), Locale.US))
    }

    @Test
    fun switcherLabelsAreFourFixedPlusViewedDate() {
        assertEquals(
            listOf("Yesterday", "Today", "Tomorrow", "Sat 26 Dec"),
            DayAgenda.switcherLabels(LocalDate.of(2026, 12, 26), today, Locale.US),
        )
        assertEquals(
            listOf("Yesterday", "Today", "Tomorrow", "Tue 22 Dec"),
            DayAgenda.switcherLabels(today, today, Locale.US),
        )
    }

    @Test
    fun segmentTargetsAndPreviousNextStepByOneDay() {
        assertEquals(today.minusDays(1), DayAgenda.segmentDate(1, today))
        assertEquals(today, DayAgenda.segmentDate(2, today))
        assertEquals(today.plusDays(1), DayAgenda.segmentDate(3, today))
        assertNull(DayAgenda.segmentDate(4, today))

        assertEquals(LocalDate.of(2026, 12, 21), DayAgenda.previousDay(today))
        assertEquals(LocalDate.of(2026, 12, 23), DayAgenda.nextDay(today))
        // No clamping: crossing month, year and leap-day boundaries simply steps one day.
        assertEquals(LocalDate.of(2026, 12, 31), DayAgenda.previousDay(LocalDate.of(2027, 1, 1)))
        assertEquals(LocalDate.of(2027, 1, 1), DayAgenda.nextDay(LocalDate.of(2026, 12, 31)))
        assertEquals(LocalDate.of(2027, 2, 28), DayAgenda.previousDay(LocalDate.of(2027, 3, 1)))
        assertEquals(LocalDate.of(2028, 2, 29), DayAgenda.nextDay(LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun segmentDescriptionsCarryTheFullDate() {
        assertEquals("Yesterday, Monday 21 December", DayAgenda.segmentDescription(1, today, today, Locale.US))
        assertEquals("Today, Tuesday 22 December", DayAgenda.segmentDescription(2, today, today, Locale.US))
        assertEquals("Tomorrow, Wednesday 23 December", DayAgenda.segmentDescription(3, today, today, Locale.US))
        assertEquals(
            "Choose a date. Showing Saturday 26 December",
            DayAgenda.segmentDescription(4, LocalDate.of(2026, 12, 26), today, Locale.US),
        )
    }
}
