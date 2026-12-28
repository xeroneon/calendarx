package dev.calendarx.app.ui

import androidx.compose.runtime.Immutable
import dev.calendarx.app.domain.Copy
import dev.calendarx.app.domain.ReadState
import dev.calendarx.app.domain.ReadStates
import dev.calendarx.app.domain.SyncError
import dev.calendarx.app.domain.SyncLabels
import java.time.ZoneId

/** Root sync state shared by every read screen. */
@Immutable
data class SyncUi(
    val initialLoad: Boolean = true,
    val syncing: Boolean = false,
    val succeeded: Boolean = false,
    val error: SyncError? = null,
    val lastSyncedAt: Long? = null,
) {
    fun readState(
        hasCachedRows: Boolean,
        visibleInWindow: Boolean,
        rowCount: Int,
        windowScoped: Boolean = true,
    ): ReadState = ReadStates.resolve(
        loading = initialLoad || (syncing && !hasCachedRows),
        succeeded = succeeded,
        error = error,
        hasCachedRows = hasCachedRows,
        visibleInWindow = visibleInWindow,
        rowCount = rowCount,
        windowScoped = windowScoped,
    )

    fun syncLabel(now: Long, zone: ZoneId): String =
        if (syncing && lastSyncedAt == null) Copy.SYNCING
        else SyncLabels.label(lastSyncedAt, now, zone)

    fun isStale(now: Long): Boolean = SyncLabels.isStale(lastSyncedAt, now, dev.calendarx.app.ui.theme.CxDims.syncStaleMinutes)

    fun offlineLine(now: Long, zone: ZoneId): String =
        SyncLabels.offlineLine(lastSyncedAt, now, zone)
}
