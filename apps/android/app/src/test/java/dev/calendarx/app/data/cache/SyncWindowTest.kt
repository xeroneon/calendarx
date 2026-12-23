package dev.calendarx.app.data.cache

import dev.calendarx.app.domain.MonthGrid
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SyncWindowTest {

    private fun snapshot(from: LocalDate, to: LocalDate) = CachedSnapshot(
        collections = emptyList(),
        items = emptyMap(),
        occurrences = emptyMap(),
        windowStart = from,
        windowEnd = to,
        lastSyncedAt = 1L,
    )

    private fun oldWindow(anchor: LocalDate): Pair<LocalDate, LocalDate> {
        val month = YearMonth.from(anchor)
        return month.atDay(1).minusDays(7) to month.atEndOfMonth().plusDays(7)
    }

    @Test
    fun syncWindowCoversSixWeekGridForDecember2026AndFebruary2027() {
        for (anchor in listOf(LocalDate.of(2026, 12, 22), LocalDate.of(2027, 2, 10))) {
            val month = YearMonth.of(anchor.year, anchor.month)
            val cells = MonthGrid.cells(month, anchor)
            val (from, to) = syncWindowFor(anchor)
            assertFalse("window starts after ${cells.first().date}", from.isAfter(cells.first().date))
            assertFalse("window ends before ${cells.last().date}", to.isBefore(cells.last().date))
            val synced = snapshot(from, to)
            assertTrue(synced.windowCovers(cells.first().date, cells.last().date))
            assertTrue(synced.windowCovers(month.atDay(1), month.atEndOfMonth()))
        }
    }

    @Test
    fun oldMonthPlusSevenDayWindowMissedTheGridTail() {
        for (anchor in listOf(LocalDate.of(2026, 12, 22), LocalDate.of(2027, 2, 10))) {
            val month = YearMonth.of(anchor.year, anchor.month)
            val cells = MonthGrid.cells(month, anchor)
            val (from, to) = oldWindow(anchor)
            // December 2026's grid ends Jan 9 (old window ended Jan 7); February 2027 ends Mar 13.
            assertFalse(snapshot(from, to).windowCovers(cells.first().date, cells.last().date))
        }
    }

    @Test
    fun syncedSnapshotMakesMonthCheckTrue() {
        val anchor = LocalDate.of(2026, 12, 22)
        val month = YearMonth.from(anchor)
        val (from, to) = syncWindowFor(anchor)
        val synced = snapshot(from, to)
        // Month's read-state check (in-month days) and its 42-cell grid both pass after a sync.
        assertTrue(synced.windowCovers(month.atDay(1), month.atEndOfMonth()))
        val cells = MonthGrid.cells(month, anchor)
        assertTrue(synced.windowCovers(cells.first().date, cells.last().date))
    }

    @Test
    fun syncWindowCoversWeekDayAndAgendaAtWindowEdges() {
        val anchors = listOf(
            LocalDate.of(2026, 11, 29),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 22),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 2, 1),
            LocalDate.of(2027, 2, 28),
        )
        for (anchor in anchors) {
            val (from, to) = syncWindowFor(anchor)
            val synced = snapshot(from, to)
            val week = MonthGrid.weekDays(anchor)
            assertTrue("week edge at $anchor", synced.windowCovers(week.first(), week.last()))
            assertTrue("day $anchor", synced.windowCovers(anchor, anchor))
            assertTrue("agenda 14 days at $anchor", synced.windowCovers(anchor, anchor.plusDays(13)))
        }
    }
}
