package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class AgendaDaySwitcherTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun daySwitcherLabelIsRelativeOnlyOnThoseExactDays() {
        assertEquals("Yesterday", DayAgenda.daySwitcherLabel(today.minusDays(1), today, Locale.US))
        assertEquals("Today", DayAgenda.daySwitcherLabel(today, today, Locale.US))
        assertEquals("Tomorrow", DayAgenda.daySwitcherLabel(today.plusDays(1), today, Locale.US))
    }

    @Test
    fun daySwitcherLabelUsesShortDateForOtherDays() {
        assertEquals("Thu 24 Dec", DayAgenda.daySwitcherLabel(today.plusDays(2), today, Locale.US))
        assertEquals("Sun 20 Dec", DayAgenda.daySwitcherLabel(today.minusDays(2), today, Locale.US))
        assertEquals("Fri 25 Dec", DayAgenda.daySwitcherLabel(LocalDate.of(2026, 12, 25), today, Locale.US))
        assertEquals("Wed 30 Sep", DayAgenda.daySwitcherLabel(LocalDate.of(2026, 9, 30), today, Locale.US))
        assertEquals("Sat 6 Feb", DayAgenda.daySwitcherLabel(LocalDate.of(2027, 2, 6), today, Locale.US))
    }

    @Test
    fun daySwitcherLabelCrossesYearBoundary() {
        val newYearsEve = LocalDate.of(2026, 12, 31)
        assertEquals("Yesterday", DayAgenda.daySwitcherLabel(LocalDate.of(2026, 12, 30), newYearsEve, Locale.US))
        assertEquals("Today", DayAgenda.daySwitcherLabel(newYearsEve, newYearsEve, Locale.US))
        assertEquals("Tomorrow", DayAgenda.daySwitcherLabel(LocalDate.of(2027, 1, 1), newYearsEve, Locale.US))
        assertEquals("Sat 2 Jan", DayAgenda.daySwitcherLabel(LocalDate.of(2027, 1, 2), newYearsEve, Locale.US))

        val newYearsDay = LocalDate.of(2027, 1, 1)
        assertEquals("Yesterday", DayAgenda.daySwitcherLabel(LocalDate.of(2026, 12, 31), newYearsDay, Locale.US))
        assertEquals("Today", DayAgenda.daySwitcherLabel(newYearsDay, newYearsDay, Locale.US))
        assertEquals("Tomorrow", DayAgenda.daySwitcherLabel(LocalDate.of(2027, 1, 2), newYearsDay, Locale.US))
        assertEquals("Wed 30 Dec", DayAgenda.daySwitcherLabel(LocalDate.of(2026, 12, 30), newYearsDay, Locale.US))
    }

    @Test
    fun daySwitcherLabelHandlesLeapDay() {
        val beforeLeap = LocalDate.of(2028, 2, 28)
        assertEquals("Tomorrow", DayAgenda.daySwitcherLabel(LocalDate.of(2028, 2, 29), beforeLeap, Locale.US))
        val leapDay = LocalDate.of(2028, 2, 29)
        assertEquals("Yesterday", DayAgenda.daySwitcherLabel(LocalDate.of(2028, 2, 28), leapDay, Locale.US))
        assertEquals("Today", DayAgenda.daySwitcherLabel(leapDay, leapDay, Locale.US))
        assertEquals("Tomorrow", DayAgenda.daySwitcherLabel(LocalDate.of(2028, 3, 1), leapDay, Locale.US))
        assertEquals("Thu 2 Mar", DayAgenda.daySwitcherLabel(LocalDate.of(2028, 3, 2), leapDay, Locale.US))
    }

    @Test
    fun daySwitcherDescriptionCarriesTheFullDate() {
        assertEquals("Today", DayAgenda.daySwitcherDescription(today, today, Locale.US))
        assertEquals(
            "Tomorrow, Wednesday 23 December",
            DayAgenda.daySwitcherDescription(today.plusDays(1), today, Locale.US),
        )
        assertEquals(
            "Yesterday, Monday 21 December",
            DayAgenda.daySwitcherDescription(today.minusDays(1), today, Locale.US),
        )
        assertEquals(
            "Friday 25 December",
            DayAgenda.daySwitcherDescription(LocalDate.of(2026, 12, 25), today, Locale.US),
        )
    }

    @Test
    fun dayDateAndFullDateLabelsUnchanged() {
        assertEquals("Tue 22 Dec", DayAgenda.dayDateLabel(LocalDate.of(2026, 12, 22), Locale.US))
        assertEquals("Sat 6 Feb", DayAgenda.dayDateLabel(LocalDate.of(2027, 2, 6), Locale.US))
        assertEquals("Mon 11 Jan", DayAgenda.dayDateLabel(LocalDate.of(2027, 1, 11), Locale.US))
        assertEquals("Tuesday 22 December", DayAgenda.fullDateLabel(LocalDate.of(2026, 12, 22), Locale.US))
        assertEquals("Friday 25 December", DayAgenda.fullDateLabel(LocalDate.of(2026, 12, 25), Locale.US))
    }

    @Test
    fun previousAndNextDayStepByOneAcrossBoundaries() {
        assertEquals(LocalDate.of(2026, 12, 21), DayAgenda.previousDay(today))
        assertEquals(LocalDate.of(2026, 12, 23), DayAgenda.nextDay(today))
        // No clamping: crossing month, year and leap-day boundaries simply steps one day.
        assertEquals(LocalDate.of(2026, 12, 31), DayAgenda.previousDay(LocalDate.of(2027, 1, 1)))
        assertEquals(LocalDate.of(2027, 1, 1), DayAgenda.nextDay(LocalDate.of(2026, 12, 31)))
        assertEquals(LocalDate.of(2027, 2, 28), DayAgenda.previousDay(LocalDate.of(2027, 3, 1)))
        assertEquals(LocalDate.of(2028, 2, 29), DayAgenda.nextDay(LocalDate.of(2028, 2, 28)))
    }
}
