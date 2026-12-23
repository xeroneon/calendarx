package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MonthGridTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun alwaysDraws42CellsInSixRows() {
        val cells = MonthGrid.cells(YearMonth.of(2026, 12), today)
        assertEquals(42, cells.size)
        assertEquals(6, MonthGrid.ROWS)
        assertEquals(42, 6 * 7)
    }

    @Test
    fun firstCellIsSundayOnOrBeforeTheFirstForUsLocale() {
        val cells = MonthGrid.cells(YearMonth.of(2026, 12), today, weekStart = DayOfWeek.SUNDAY)
        // December 1 2026 is a Tuesday; the grid starts Sunday November 29.
        assertEquals(LocalDate.of(2026, 11, 29), cells.first().date)
        assertEquals(DayOfWeek.SUNDAY, cells.first().date.dayOfWeek)
        assertFalse(cells.first().inMonth)
        assertTrue(cells.first { it.date == LocalDate.of(2026, 12, 1) }.inMonth)
        // Last cell is Saturday January 9 2027.
        assertEquals(LocalDate.of(2027, 1, 9), cells.last().date)
        assertEquals(DayOfWeek.SATURDAY, cells.last().date.dayOfWeek)
    }

    @Test
    fun mondayWeekStartGridStartsOnMonday() {
        val cells = MonthGrid.cells(YearMonth.of(2026, 12), today, weekStart = DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2026, 11, 30), cells.first().date)
        assertEquals(DayOfWeek.MONDAY, cells.first().date.dayOfWeek)
        assertEquals(42, cells.size)
    }

    @Test
    fun todayCellCarriesIsTodayAndSelectedIsIndependent() {
        val cells = MonthGrid.cells(YearMonth.of(2026, 12), today, selected = LocalDate.of(2026, 12, 10))
        val todayCell = cells.single { it.isToday }
        assertEquals(today, todayCell.date)
        val selectedCell = cells.single { it.selected }
        assertEquals(LocalDate.of(2026, 12, 10), selectedCell.date)
        assertFalse(selectedCell.isToday)
    }

    @Test
    fun outsideMonthDaysAreFlaggedAndNotToday() {
        val cells = MonthGrid.cells(YearMonth.of(2026, 12), today)
        val outside = cells.filter { !it.inMonth }
        assertEquals(11, outside.size)
        assertTrue(outside.none { it.isToday })
        assertTrue(outside.none { it.selected })
    }

    @Test
    fun weekDaysAlwaysReturnsSevenStartingAtWeekStart() {
        val week = MonthGrid.weekDays(LocalDate.of(2026, 12, 22), DayOfWeek.SUNDAY)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 20), week.first())
        assertEquals(LocalDate.of(2026, 12, 26), week.last())
        assertEquals(DayOfWeek.SUNDAY, week.first().dayOfWeek)
    }

    @Test
    fun februaryLeapYearFills42CellsWithoutCrashing() {
        val cells = MonthGrid.cells(YearMonth.of(2028, 2), LocalDate.of(2028, 2, 1))
        assertEquals(42, cells.size)
        assertTrue(cells.any { it.date == LocalDate.of(2028, 2, 29) && it.inMonth })
    }
}
