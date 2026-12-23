package dev.calendarx.app.data.cache

import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.domain.SyncError
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

sealed interface SyncOutcome {
    data object Ok : SyncOutcome
    data object AuthExpired : SyncOutcome
    data class Failed(val error: SyncError) : SyncOutcome
}

/** Result of a single-collection refresh; the caller merges the rows into the visible snapshot. */
sealed interface CollectionSyncOutcome {
    data class Ok(
        val items: List<CalendarItemDto>,
        val occurrences: List<OccurrenceDto>,
        val syncedAt: Long,
    ) : CollectionSyncOutcome

    data object AuthExpired : CollectionSyncOutcome
    data class Failed(val error: SyncError) : CollectionSyncOutcome
}

/**
 * Window covering the visible month's full 6-week (42-cell) grid — including the leading and
 * trailing days the Month screen checks — and always the agenda's 14 days.
 */

fun syncWindowFor(anchor: LocalDate): Pair<LocalDate, LocalDate> {
    val month = YearMonth.from(anchor)
    val gridStart = MonthGrid.firstCellDate(month, MonthGrid.weekStartsOn())
    val gridEnd = gridStart.plusDays((MonthGrid.CELLS - 1).toLong())
    val from = minOf(gridStart, anchor.minusDays(7))
    val to = maxOf(gridEnd, anchor.plusDays(14))
    return from to to
}

private data class CalendarFetch(
    val calendar: CalendarCollectionDto,
    val items: List<CalendarItemDto>? = null,
    val occurrences: List<OccurrenceDto>? = null,
    val error: ApiResult.Err? = null,
)

/**
 * Snapshot pull (plan §3): collections → items + server-expanded occurrences for the window.
 * Any failed fetch aborts the whole snapshot so the previous Room cache stays intact — a
 * failed read is never mistaken for an empty calendar. Collection fetches run in parallel
 * so cold start/resume sync is one round-trip of latency instead of 2×N sequential calls.
 */
class SnapshotSync(
    private val api: ApiClient,
    private val repository: SnapshotRepository,
) {
    suspend fun sync(
        origin: String,
        token: String,
        zone: ZoneId,
        anchor: LocalDate,
        nowMillis: Long,
    ): SyncOutcome {
        val (windowStart, windowEnd) = syncWindowFor(anchor)
        val startInstant = Agenda.dayBounds(windowStart, zone).first
        val endInstant = Agenda.dayBounds(windowEnd, zone).second
        val startIso = startInstant.toString()
        val endIso = endInstant.toString()

        val calendars = when (val result = api.listCalendars(origin, token)) {
            is ApiResult.Ok -> result.value
            is ApiResult.Err -> return failed(result, zone, nowMillis)
        }
        val fetched = coroutineScope {
            calendars.map { calendar ->
                async {
                    coroutineScope {
                        val itemsDeferred = async { api.listItems(origin, token, calendar.key) }
                        val occDeferred = async { api.occurrences(origin, token, calendar.key, startIso, endIso) }
                        val itemsResult = itemsDeferred.await()
                        if (itemsResult is ApiResult.Err) {
                            return@coroutineScope CalendarFetch(calendar, error = itemsResult)
                        }
                        val occResult = occDeferred.await()
                        if (occResult is ApiResult.Err) {
                            return@coroutineScope CalendarFetch(calendar, error = occResult)
                        }
                        CalendarFetch(
                            calendar = calendar,
                            items = (itemsResult as ApiResult.Ok).value,
                            occurrences = (occResult as ApiResult.Ok).value,
                        )
                    }
                }
            }.map { it.await() }
        }
        val failedFetch = fetched.firstOrNull { it.error != null }
        if (failedFetch?.error != null) {
            return failed(failedFetch.error, zone, nowMillis)
        }
        val items = fetched.associate { it.calendar.key to it.items.orEmpty() }
        val occurrences = fetched.associate { it.calendar.key to it.occurrences.orEmpty() }
        repository.replace(
            collections = calendars,
            items = items,
            occurrences = occurrences,
            windowStart = windowStart,
            windowEnd = windowEnd,
            syncedAt = nowMillis,
            now = nowMillis,
        )
        return SyncOutcome.Ok
    }

    /**
     * Fetches one collection's items + expanded occurrences in parallel (XER-868/XER-873)
     * without touching Room; the app overlays the returned rows on its optimistic state
     * and persists the merged snapshot in order.
     */
    suspend fun syncCollection(
        origin: String,
        token: String,
        zone: ZoneId,
        anchor: LocalDate,
        calendarKey: String,
        nowMillis: Long,
    ): CollectionSyncOutcome {
        val (windowStart, windowEnd) = syncWindowFor(anchor)
        val startIso = Agenda.dayBounds(windowStart, zone).first.toString()
        val endIso = Agenda.dayBounds(windowEnd, zone).second.toString()
        val (itemsResult, occResult) = coroutineScope {
            val itemsDeferred = async { api.listItems(origin, token, calendarKey) }
            val occDeferred = async { api.occurrences(origin, token, calendarKey, startIso, endIso) }
            itemsDeferred.await() to occDeferred.await()
        }
        if (itemsResult is ApiResult.Err) return collectionFailed(itemsResult, zone, nowMillis)
        if (occResult is ApiResult.Err) return collectionFailed(occResult, zone, nowMillis)
        return CollectionSyncOutcome.Ok(
            items = (itemsResult as ApiResult.Ok).value,
            occurrences = (occResult as ApiResult.Ok).value,
            syncedAt = nowMillis,
        )
    }

    private suspend fun failed(
        result: ApiResult.Err,
        zone: ZoneId,
        nowMillis: Long,
    ): SyncOutcome {
        if (result.httpStatus == 401 || result.code == "auth_required") return SyncOutcome.AuthExpired
        val offline = result.code == "network"
        repository.recordFailure(result.message, offline, nowMillis)
        return SyncOutcome.Failed(SyncError(result.message, result.code, offline))
    }

    private suspend fun collectionFailed(
        result: ApiResult.Err,
        zone: ZoneId,
        nowMillis: Long,
    ): CollectionSyncOutcome {
        if (result.httpStatus == 401 || result.code == "auth_required") return CollectionSyncOutcome.AuthExpired
        val offline = result.code == "network"
        repository.recordFailure(result.message, offline, nowMillis)
        return CollectionSyncOutcome.Failed(SyncError(result.message, result.code, offline))
    }

    companion object {
        fun collectionsOrEmpty(list: List<CalendarCollectionDto>): List<CalendarCollectionDto> = list
    }
}
