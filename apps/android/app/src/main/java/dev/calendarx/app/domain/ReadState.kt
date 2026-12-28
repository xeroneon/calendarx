package dev.calendarx.app.domain

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

/** Network/sync failure that drives the honest read states (design §4.11). */
data class SyncError(
    val message: String,
    val code: String? = null,
    val offline: Boolean = false,
)

sealed interface ReadState {
    data object Loading : ReadState
    data object Loaded : ReadState
    data object Empty : ReadState
    data class Failed(val cached: Boolean) : ReadState
    data class Offline(val cached: Boolean, val inWindow: Boolean) : ReadState
}

/**
 * One pure mapping for every screen's read state (design §4.11 / §5).
 * `Empty` is only reachable after a successful read; a failure with cache shows cached rows
 * plus the error card; a failure without cache is "Nothing loaded yet".
 */
object ReadStates {
    fun resolve(
        loading: Boolean,
        succeeded: Boolean,
        error: SyncError?,
        hasCachedRows: Boolean,
        visibleInWindow: Boolean,
        rowCount: Int,
        /**
         * Whether this screen's rows depend on the synced date window. Calendar
         * views do (an unsynced month is "Offline — not saved"); collection-wide
         * lists like Reminders do not — their rows are in the snapshot no matter
         * which month was last synced, so an out-of-window sync must not render
         * them as offline.
         */
        windowScoped: Boolean = true,
    ): ReadState = when {
        loading && !hasCachedRows -> ReadState.Loading
        error != null -> {
            if (error.offline) {
                ReadState.Offline(cached = hasCachedRows, inWindow = visibleInWindow)
            } else {
                ReadState.Failed(cached = hasCachedRows)
            }
        }
        !succeeded -> ReadState.Loading
        windowScoped && !visibleInWindow -> ReadState.Offline(cached = hasCachedRows, inWindow = false)
        rowCount == 0 -> ReadState.Empty
        else -> ReadState.Loaded
    }
}

/** Port of the web's `lastSyncedLabel` (lib/sync.ts). */
object SyncLabels {
    private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun label(lastSyncedAtMillis: Long?, nowMillis: Long, zone: ZoneId): String {
        if (lastSyncedAtMillis == null || lastSyncedAtMillis <= 0L) return Copy.NOT_SYNCED_YET
        val deltaSec = max(0L, ((nowMillis - lastSyncedAtMillis) / 1000.0).roundToLong())
        if (deltaSec < 60) return "Synced just now"
        val deltaMin = (deltaSec / 60.0).roundToLong()
        if (deltaMin < 60) return "Synced $deltaMin min ago"
        val time = java.time.Instant.ofEpochMilli(lastSyncedAtMillis).atZone(zone).format(clock)
        return "Synced $time"
    }

    /** Offline bar line 2: "Last synced 2 h ago" style bucket. */
    fun offlineLine(lastSyncedAtMillis: Long?, nowMillis: Long, zone: ZoneId): String {
        if (lastSyncedAtMillis == null || lastSyncedAtMillis <= 0L) return Copy.NOT_SYNCED_YET
        val deltaSec = max(0L, ((nowMillis - lastSyncedAtMillis) / 1000.0).roundToLong())
        return when {
            deltaSec < 60 -> "Last synced just now"
            deltaSec < 3600 -> "Last synced ${deltaSec / 60} min ago"
            deltaSec < 86400 -> "Last synced ${deltaSec / 3600} h ago"
            else -> {
                val time = java.time.Instant.ofEpochMilli(lastSyncedAtMillis).atZone(zone).format(clock)
                "Last synced $time"
            }
        }
    }

    fun isStale(lastSyncedAtMillis: Long?, nowMillis: Long, staleMinutes: Int = 30): Boolean {
        if (lastSyncedAtMillis == null) return false
        return nowMillis - lastSyncedAtMillis > staleMinutes * 60_000L
    }
}

/** Label helpers shared by the read screens. */
object Labels {
    private val longDay = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)
    private val shortDay = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    private val monthShort = DateTimeFormatter.ofPattern("MMM", Locale.US)
    private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun monthTitle(month: java.time.YearMonth): String = monthTitle.format(month.atDay(1))

    fun weekRange(weekStart: java.time.LocalDate): String {
        val end = weekStart.plusDays(6)
        return if (weekStart.month == end.month) {
            "${monthShort.format(weekStart)} ${weekStart.dayOfMonth} – ${end.dayOfMonth}"
        } else {
            "${monthShort.format(weekStart)} ${weekStart.dayOfMonth} – ${monthShort.format(end)} ${end.dayOfMonth}"
        }
    }

    fun shortDate(date: java.time.LocalDate): String = shortDay.format(date)
    fun longDate(date: java.time.LocalDate): String = longDay.format(date)

    /** "December 2026" style date range used by the outside-saved-range copy. */
    fun savedRange(start: java.time.LocalDate, end: java.time.LocalDate): String =
        "${shortDay.format(start)} – ${shortDay.format(end)}"

    fun hm(dateTime: LocalDateTime): String = clock.format(dateTime)
    fun instantHm(instant: java.time.Instant, zone: ZoneId): String =
        instant.atZone(zone).format(clock)
}
