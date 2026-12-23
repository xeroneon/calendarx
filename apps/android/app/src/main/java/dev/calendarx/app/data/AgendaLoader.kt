package dev.calendarx.app.data

import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.domain.Agenda
import dev.calendarx.app.domain.AgendaDay
import dev.calendarx.app.domain.AgendaOccurrence
import java.time.LocalDate
import java.time.ZoneId

data class TodayAgenda(
    val calendars: List<CalendarCollectionDto>,
    val days: List<AgendaDay>,
    val todayKey: String,
)

/**
 * P0 agenda load: `GET /api/calendar` → for each calendar its items (titles) and today's
 * server-expanded occurrences (`GET /api/calendar/:key/occurrences?start=&end=`).
 * Any failed request fails the whole load so the screen shows error + retry instead of an
 * empty calendar.
 */
suspend fun loadTodayAgenda(
    api: ApiClient,
    origin: String,
    sessionToken: String,
    zone: ZoneId,
    today: LocalDate = LocalDate.now(zone),
): ApiResult<TodayAgenda> {
    val calendars = when (val result = api.listCalendars(origin, sessionToken)) {
        is ApiResult.Ok -> result.value
        is ApiResult.Err -> return result
    }
    val (start, end) = Agenda.dayBounds(today, zone)
    val startIso = start.toString()
    val endIso = end.toString()
    val occurrences = mutableListOf<AgendaOccurrence>()
    for (calendar in calendars) {
        val items = when (val result = api.listItems(origin, sessionToken, calendar.key)) {
            is ApiResult.Ok -> result.value
            is ApiResult.Err -> return result
        }
        val expanded = when (
            val result = api.occurrences(origin, sessionToken, calendar.key, startIso, endIso)
        ) {
            is ApiResult.Ok -> result.value
            is ApiResult.Err -> return result
        }
        val summaries = items.associate { it.uid to it.summary }
        for (occurrence in expanded) {
            val summary = summaries[occurrence.uid]?.takeIf { it.isNotBlank() } ?: "(untitled)"
            occurrences += AgendaOccurrence(
                uid = occurrence.uid,
                calendarKey = calendar.key,
                calendarName = calendar.displayName.ifBlank { calendar.key },
                calendarColor = calendar.color,
                summary = summary,
                startUtc = occurrence.startUtc,
                endUtc = occurrence.endUtc,
                startLocal = occurrence.startLocal,
                allDay = occurrence.allDay,
            )
        }
    }
    return ApiResult.Ok(
        TodayAgenda(
            calendars = calendars,
            days = Agenda.groupByDay(occurrences, zone, today),
            todayKey = today.toString(),
        )
    )
}
