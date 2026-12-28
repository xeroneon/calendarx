package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ReadStateTest {

    @Test
    fun loadingWithoutCacheIsLoading() {
        val state = ReadStates.resolve(
            loading = true,
            succeeded = false,
            error = null,
            hasCachedRows = false,
            visibleInWindow = true,
            rowCount = 0,
        )
        assertEquals(ReadState.Loading, state)
    }

    @Test
    fun failedWithCacheShowsErrorAndCachedRows() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("CalDAV timeout", "caldav_error", offline = false),
            hasCachedRows = true,
            visibleInWindow = true,
            rowCount = 5,
        )
        assertEquals(ReadState.Failed(cached = true), state)
        assertNotEquals(ReadState.Empty, state)
    }

    @Test
    fun failedWithoutCacheIsNothingLoadedNeverEmpty() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("CalDAV timeout", "caldav_error", offline = false),
            hasCachedRows = false,
            visibleInWindow = true,
            rowCount = 0,
        )
        assertEquals(ReadState.Failed(cached = false), state)
        assertNotEquals(ReadState.Empty, state)
    }

    @Test
    fun offlineWithCacheInWindowShowsCachedRows() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("network", "network", offline = true),
            hasCachedRows = true,
            visibleInWindow = true,
            rowCount = 3,
        )
        assertEquals(ReadState.Offline(cached = true, inWindow = true), state)
    }

    @Test
    fun offlineOutsideWindowIsExplicit() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("network", "network", offline = true),
            hasCachedRows = true,
            visibleInWindow = false,
            rowCount = 0,
        )
        assertEquals(ReadState.Offline(cached = true, inWindow = false), state)
        assertNotEquals(ReadState.Empty, state)
    }

    @Test
    fun emptyIsOnlyReachableAfterASuccessfulRead() {
        val empty = ReadStates.resolve(
            loading = false,
            succeeded = true,
            error = null,
            hasCachedRows = false,
            visibleInWindow = true,
            rowCount = 0,
        )
        assertEquals(ReadState.Empty, empty)

        val failed = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("x", offline = false),
            hasCachedRows = false,
            visibleInWindow = true,
            rowCount = 0,
        )
        assertNotEquals(ReadState.Empty, failed)
    }

    @Test
    fun loadedWithRowsAfterSuccess() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = true,
            error = null,
            hasCachedRows = true,
            visibleInWindow = true,
            rowCount = 2,
        )
        assertEquals(ReadState.Loaded, state)
    }

    @Test
    fun offlineCacheColdIsReportedAsNotCached() {
        val state = ReadStates.resolve(
            loading = false,
            succeeded = false,
            error = SyncError("network", offline = true),
            hasCachedRows = false,
            visibleInWindow = false,
            rowCount = 0,
        )
        assertEquals(ReadState.Offline(cached = false, inWindow = false), state)
    }

    @Test
    fun nonWindowScopedListIsNotOfflineWhenLastSyncWasForAnotherMonth() {
        // Reminders tab after browsing Month/Week ahead: sync succeeded, the cached
        // window just doesn't cover today. The snapshot rows are still live data.
        val loaded = ReadStates.resolve(
            loading = false,
            succeeded = true,
            error = null,
            hasCachedRows = true,
            visibleInWindow = false,
            rowCount = 1,
            windowScoped = false,
        )
        assertEquals(ReadState.Loaded, loaded)

        val empty = ReadStates.resolve(
            loading = false,
            succeeded = true,
            error = null,
            hasCachedRows = true,
            visibleInWindow = false,
            rowCount = 0,
            windowScoped = false,
        )
        assertEquals(ReadState.Empty, empty)
    }
}

class SyncLabelTest {
    private val zone = ZoneId.of("UTC")
    private val now = 1_766_400_000_000L // 2025-12-23T16:00:00Z

    @Test
    fun nullOrZeroIsNotSyncedYet() {
        assertEquals("Not synced yet", SyncLabels.label(null, now, zone))
        assertEquals("Not synced yet", SyncLabels.label(0L, now, zone))
    }

    @Test
    fun underAMinuteIsJustNow() {
        assertEquals("Synced just now", SyncLabels.label(now - 30_000, now, zone))
        assertEquals("Synced just now", SyncLabels.label(now - 59_000, now, zone))
    }

    @Test
    fun minutesBucket() {
        assertEquals("Synced 1 min ago", SyncLabels.label(now - 60_000, now, zone))
        assertEquals("Synced 2 min ago", SyncLabels.label(now - 120_000, now, zone))
        assertEquals("Synced 59 min ago", SyncLabels.label(now - 59 * 60_000, now, zone))
    }

    @Test
    fun overAnHourUsesClockTime() {
        val label = SyncLabels.label(now - 2 * 3_600_000, now, zone)
        assertTrue(label.startsWith("Synced "))
        assertTrue(Regex("""Synced \d{2}:\d{2}""").matches(label))
    }

    @Test
    fun offlineLineUsesHourBucket() {
        assertEquals("Last synced 2 h ago", SyncLabels.offlineLine(now - 2 * 3_600_000, now, zone))
        assertEquals("Last synced 15 min ago", SyncLabels.offlineLine(now - 15 * 60_000, now, zone))
        assertEquals("Last synced just now", SyncLabels.offlineLine(now - 10_000, now, zone))
    }

    @Test
    fun staleAfterThirtyMinutes() {
        assertFalse(SyncLabels.isStale(now - 29 * 60_000, now, 30))
        assertTrue(SyncLabels.isStale(now - 31 * 60_000, now, 30))
        assertFalse(SyncLabels.isStale(null, now, 30))
    }
}
