package dev.calendarx.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class MonthCell(
    val date: LocalDate,
    val inMonth: Boolean,
    val isToday: Boolean,
    val selected: Boolean = false,
)

/**
 * Month grid model (design §4.2 / §10): always 42 cells (6 rows), starting on the locale's
 * `weekStartsOn` (Sunday in en-US) on/before the 1st of the month.
 */
object MonthGrid {
    const val CELLS = 42
    const val ROWS = 6

    fun weekStartsOn(locale: Locale = Locale.US): DayOfWeek =
        if (locale.country == "US" || locale.country == "CA" || locale.country == "JP") {
            DayOfWeek.SUNDAY
        } else {
            DayOfWeek.MONDAY
        }

    fun firstCellDate(month: YearMonth, weekStart: DayOfWeek = DayOfWeek.SUNDAY): LocalDate {
        val first = month.atDay(1)
        val diff = (first.dayOfWeek.value - weekStart.value + 7) % 7
        return first.minusDays(diff.toLong())
    }

    fun cells(
        month: YearMonth,
        today: LocalDate,
        selected: LocalDate? = null,
        weekStart: DayOfWeek = DayOfWeek.SUNDAY,
    ): List<MonthCell> {
        val start = firstCellDate(month, weekStart)
        return List(CELLS) { index ->
            val date = start.plusDays(index.toLong())
            MonthCell(
                date = date,
                inMonth = YearMonth.from(date) == month,
                isToday = date == today,
                selected = date == selected,
            )
        }
    }

    /** The 7 dates of the week containing [date], starting at [weekStart]. */
    fun weekDays(date: LocalDate, weekStart: DayOfWeek = DayOfWeek.SUNDAY): List<LocalDate> {
        val adjusted = date.with(TemporalAdjusters.previousOrSame(weekStart))
        return List(7) { adjusted.plusDays(it.toLong()) }
    }

    fun monthOf(date: LocalDate): YearMonth = YearMonth.from(date)
}
