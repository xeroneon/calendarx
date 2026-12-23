package dev.calendarx.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One server-expanded occurrence joined with its item summary and calendar identity. */
data class AgendaOccurrence(
    val uid: String,
    val calendarKey: String,
    val calendarName: String,
    val calendarColor: String?,
    val summary: String,
    val startUtc: String,
    val endUtc: String,
    val startLocal: String,
    val allDay: Boolean,
)

data class AgendaRow(
    val id: String,
    val summary: String,
    val timeLabel: String,
    val allDay: Boolean,
    val calendarName: String,
    val calendarColor: String?,
    val startUtc: String,
)

data class AgendaDay(
    val date: String,
    val label: String,
    val rows: List<AgendaRow>,
)

/**
 * Pure occurrence → day grouping, ported from the web agenda semantics
 * (`apps/web/src/lib/agenda.ts`, `calendar.ts:occDay`):
 * - all-day occurrences land on the day named by `startLocal` (wall-clock date),
 * - timed occurrences land on the local calendar day of `startUtc` in [zone],
 * - within a day all-day rows sort first, then timed rows by `startUtc`, then summary.
 */
object Agenda {
    private val localKey = Regex("""^(\d+)-(\d+)-(\d+)(?:T(\d+):(\d+))?$""")
    private val dayLabelFormat = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /** Local midnight boundaries of [date] in [zone], as UTC instants for the query params. */
    fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Instant, Instant> {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        return start to end
    }

    /** Parse the server's compact `startLocal` (`2026-12-22` or `2026-12-22T9:5`). */
    fun parseLocalDate(startLocal: String): LocalDate? {
        val match = localKey.matchEntire(startLocal.trim()) ?: return null
        return try {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun occurrenceDate(occurrence: AgendaOccurrence, zone: ZoneId): LocalDate {
        val local = parseLocalDate(occurrence.startLocal)
        if (occurrence.allDay && local != null) return local
        val instantDate = runCatching {
            Instant.parse(occurrence.startUtc).atZone(zone).toLocalDate()
        }.getOrNull()
        return instantDate ?: local ?: LocalDate.of(1970, 1, 1)
    }

    fun timeLabel(occurrence: AgendaOccurrence, zone: ZoneId): String {
        if (occurrence.allDay) return "All day"
        val start = runCatching { Instant.parse(occurrence.startUtc) }.getOrNull() ?: return ""
        val end = runCatching { Instant.parse(occurrence.endUtc) }.getOrNull()
        val startText = start.atZone(zone).format(timeFormat)
        if (end == null || !end.isAfter(start)) return startText
        return "$startText – ${end.atZone(zone).format(timeFormat)}"
    }

    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> dayLabelFormat.format(date)
    }

    fun groupByDay(
        occurrences: List<AgendaOccurrence>,
        zone: ZoneId,
        today: LocalDate,
    ): List<AgendaDay> {
        val grouped = occurrences.groupBy { occurrenceDate(it, zone) }
        return grouped.keys.sorted().map { date ->
            val rows = grouped.getValue(date)
                .map { occurrence ->
                    AgendaRow(
                        id = "${occurrence.calendarKey}|${occurrence.uid}|${occurrence.startLocal}|${occurrence.startUtc}",
                        summary = occurrence.summary.ifBlank { "(untitled)" },
                        timeLabel = timeLabel(occurrence, zone),
                        allDay = occurrence.allDay,
                        calendarName = occurrence.calendarName,
                        calendarColor = occurrence.calendarColor,
                        startUtc = occurrence.startUtc,
                    ) to occurrence
                }
                .sortedWith(
                    compareBy<Pair<AgendaRow, AgendaOccurrence>>(
                        { if (it.second.allDay) 0 else 1 },
                        { it.second.startUtc },
                        { it.first.summary.lowercase(Locale.US) },
                        { it.first.id },
                    )
                )
                .map { it.first }
            AgendaDay(
                date = date.toString(),
                label = dayLabel(date, today),
                rows = rows,
            )
        }
    }
}
