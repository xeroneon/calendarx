package dev.calendarx.app.domain

import dev.calendarx.app.ui.SyncUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class AgendaDayStateTest {
    private val date = LocalDate.of(2026, 12, 22)
    private val empty = DayAgenda(date, emptyList(), emptyList(), emptyList(), 0)
    private val block = DayBlock(
        id = "work|u1|2026-12-22|2026-12-22T09:00:00Z",
        uid = "u1",
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = null,
        title = "Standup",
        location = null,
        startMin = 540,
        endMin = 570,
        startsBeforeDay = false,
        continuesAfterDay = false,
    )
    private val full = DayAgenda(date, emptyList(), emptyList(), listOf(block), 0)

    @Test
    fun loadingAlwaysWins() {
        for (hasCache in listOf(true, false)) {
            for (inWindow in listOf(true, false)) {
                for (day in listOf(empty, full)) {
                    assertEquals(DayContent.Loading, DayAgenda.dayContentFor(ReadState.Loading, hasCache, inWindow, day))
                }
            }
        }
    }

    @Test
    fun failureWithoutCacheIsColdEvenInWindow() {
        assertEquals(
            DayContent.FailedCold,
            DayAgenda.dayContentFor(ReadState.Failed(cached = false), hasCache = false, inWindow = true, day = full),
        )
        assertEquals(
            DayContent.FailedCold,
            DayAgenda.dayContentFor(ReadState.Failed(cached = false), hasCache = false, inWindow = false, day = full),
        )
        assertEquals(
            DayContent.FailedCold,
            DayAgenda.dayContentFor(ReadState.Offline(cached = false, inWindow = false), hasCache = false, inWindow = false, day = full),
        )
    }

    @Test
    fun failedWithCacheShowsDayEmptyOrOutOfWindow() {
        assertEquals(
            DayContent.Day(full),
            DayAgenda.dayContentFor(ReadState.Failed(cached = true), hasCache = true, inWindow = true, day = full),
        )
        assertEquals(
            DayContent.Empty,
            DayAgenda.dayContentFor(ReadState.Failed(cached = true), hasCache = true, inWindow = true, day = empty),
        )
        assertEquals(
            DayContent.OutOfWindow(offline = false),
            DayAgenda.dayContentFor(ReadState.Failed(cached = true), hasCache = true, inWindow = false, day = full),
        )
    }

    @Test
    fun offlineWithCacheUsesDayScopeForOutOfWindow() {
        assertEquals(
            DayContent.OutOfWindow(offline = true),
            DayAgenda.dayContentFor(ReadState.Offline(cached = true, inWindow = false), hasCache = true, inWindow = false, day = full),
        )
        assertEquals(
            DayContent.Day(full),
            DayAgenda.dayContentFor(ReadState.Offline(cached = true, inWindow = true), hasCache = true, inWindow = true, day = full),
        )
        assertEquals(
            DayContent.Empty,
            DayAgenda.dayContentFor(ReadState.Offline(cached = true, inWindow = true), hasCache = true, inWindow = true, day = empty),
        )
    }

    @Test
    fun loadedOnlineFarDateIsOutOfWindowFalse() {
        assertEquals(
            DayContent.OutOfWindow(offline = false),
            DayAgenda.dayContentFor(ReadState.Loaded, hasCache = true, inWindow = false, day = full),
        )
        assertEquals(
            DayContent.Day(full),
            DayAgenda.dayContentFor(ReadState.Loaded, hasCache = true, inWindow = true, day = full),
        )
        assertEquals(
            DayContent.Empty,
            DayAgenda.dayContentFor(ReadState.Loaded, hasCache = true, inWindow = true, day = empty),
        )
    }

    @Test
    fun slotNeverReportsReadStateEmptySoContentOwnsTheEmptyDay() {
        val slot = SyncUi(initialLoad = false, succeeded = true)
            .readState(hasCachedRows = true, visibleInWindow = true, rowCount = 1)
        assertEquals(ReadState.Loaded, slot)
        assertNotEquals(ReadState.Empty, slot)
        // With the Agenda's call shape, an empty day maps to Empty only from the day model.
        assertEquals(DayContent.Empty, DayAgenda.dayContentFor(slot, hasCache = true, inWindow = true, day = empty))
    }
}
