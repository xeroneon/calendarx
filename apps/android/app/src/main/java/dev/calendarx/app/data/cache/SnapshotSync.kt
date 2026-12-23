package dev.calendarx.app.data.cache

import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.MonthGrid
import dev.calendarx.app.domain.SyncError
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

sealed interface SyncOutcome {
    data object Ok : SyncOutcome
    data object AuthExpired : SyncOutcome
    data class Failed(val error: SyncError) : SyncOutcome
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

/**
 * Snapshot pull (plan §3): collections → items + server-expanded occurrences for the window.
 * Any failed fetch aborts the whole snapshot so the previous Room cache stays intact — a
 * failed read is never mistaken for an empty calendar.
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
        val items = mutableMapOf<String, List<CalendarItemDto>>()
        val occurrences = mutableMapOf<String, List<OccurrenceDto>>()
        for (calendar in calendars) {
            val calendarItems = when (val result = api.listItems(origin, token, calendar.key)) {
                is ApiResult.Ok -> result.value
                is ApiResult.Err -> return failed(result, zone, nowMillis)
            }
            val expanded = when (
                val result = api.occurrences(origin, token, calendar.key, startIso, endIso)
            ) {
                is ApiResult.Ok -> result.value
                is ApiResult.Err -> return failed(result, zone, nowMillis)
            }
            items[calendar.key] = calendarItems
            occurrences[calendar.key] = expanded
        }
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
     * Post-write refresh for the affected collection only (XER-868): re-fetches that
     * collection's items + expanded occurrences for the same visible window and swaps
     * its Room rows in one transaction. Any failed fetch leaves the cache untouched.
     */
    suspend fun syncCollection(
        origin: String,
        token: String,
        zone: ZoneId,
        anchor: LocalDate,
        calendarKey: String,
        nowMillis: Long,
    ): SyncOutcome {
        val (windowStart, windowEnd) = syncWindowFor(anchor)
        val startIso = Agenda.dayBounds(windowStart, zone).first.toString()
        val endIso = Agenda.dayBounds(windowEnd, zone).second.toString()
        val items = when (val result = api.listItems(origin, token, calendarKey)) {
            is ApiResult.Ok -> result.value
            is ApiResult.Err -> return failed(result, zone, nowMillis)
        }
        val occurrences = when (val result = api.occurrences(origin, token, calendarKey, startIso, endIso)) {
            is ApiResult.Ok -> result.value
            is ApiResult.Err -> return failed(result, zone, nowMillis)
        }
        repository.replaceCollection(
            calendarKey = calendarKey,
            items = items,
            occurrences = occurrences,
            syncedAt = nowMillis,
            now = nowMillis,
        )
        return SyncOutcome.Ok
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

    companion object {
        fun collectionsOrEmpty(list: List<CalendarCollectionDto>): List<CalendarCollectionDto> = list
    }
}
