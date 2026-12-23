package dev.calendarx.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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
    val location: String? = null,
    val description: String? = null,
)

/** A VTODO row in the shared agenda/tasks models. */
data class TaskItem(
    val uid: String,
    val calendarKey: String,
    val calendarName: String,
    val calendarColor: String?,
    val summary: String,
    val status: String? = null,
    val dueDate: LocalDate? = null,
    val dueTime: String? = null,
    val percentComplete: Int? = null,
    val description: String? = null,
    val location: String? = null,
    val completed: Boolean = status == "COMPLETED",
    val cancelled: Boolean = status == "CANCELLED",
)

data class AgendaRow(
    val id: String,
    val summary: String,
    val timeLabel: String,
    val allDay: Boolean,
    val calendarName: String,
    val calendarColor: String?,
    val startUtc: String,
    val kind: String = "event",
    val completed: Boolean = false,
    val percent: Int? = null,
    val uid: String = "",
    val calendarKey: String = "",
    val overdue: Boolean = false,
    val location: String? = null,
    val description: String? = null,
)

data class AgendaDay(
    val date: String,
    val label: String,
    val rows: List<AgendaRow>,
)

data class AgendaList(
    val sections: List<AgendaDay>,
    val undated: List<AgendaRow>,
    val total: Int,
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
    private val shortDateFormat = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    /** Local midnight boundaries of [date] in [zone], as UTC instants for the query params. */
    fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Instant, Instant> {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        return start to end
    }

    /** UTC window covering a list of local days (inclusive start, exclusive end). */
    fun windowBounds(days: List<LocalDate>, zone: ZoneId): Pair<Instant, Instant> {
        val first = days.minOrNull() ?: LocalDate.now(zone)
        val last = days.maxOrNull() ?: first
        return dayBounds(first, zone).first to dayBounds(last, zone).second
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

    fun parseLocalTime(startLocal: String): LocalTime? {
        val match = localKey.matchEntire(startLocal.trim()) ?: return null
        val h = match.groupValues[4]
        val m = match.groupValues[5]
        if (h.isEmpty() || m.isEmpty()) return null
        return try {
            LocalTime.of(h.toInt(), m.toInt())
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
                        kind = "event",
                        uid = occurrence.uid,
                        calendarKey = occurrence.calendarKey,
                        location = occurrence.location,
                        description = occurrence.description,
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

    /** Rolling window days: today plus `count - 1`. */
    fun agendaWindowDays(today: LocalDate, count: Int = 14): List<LocalDate> =
        List(count.coerceAtLeast(1)) { today.plusDays(it.toLong()) }

    /**
     * Port of the web `buildAgenda` (apps/web/src/lib/agenda.ts): expanded occurrences and
     * dated tasks in one chronological list, all-day events first, then start time, events
     * before tasks at the same instant; undated tasks trail in their own "No date" section.
     */
    fun buildAgenda(
        occurrences: List<AgendaOccurrence>,
        tasks: List<TaskItem>,
        zone: ZoneId,
        today: LocalDate,
        days: List<LocalDate> = agendaWindowDays(today),
    ): AgendaList {
        val window = days.toSet()
        val byDay = mutableMapOf<LocalDate, MutableList<AgendaRow>>()

        for (occurrence in occurrences) {
            val day = occurrenceDate(occurrence, zone)
            if (day !in window) continue
            byDay.getOrPut(day) { mutableListOf() } += AgendaRow(
                id = "${occurrence.calendarKey}|${occurrence.uid}|${occurrence.startLocal}|${occurrence.startUtc}",
                summary = occurrence.summary.ifBlank { "(untitled)" },
                timeLabel = timeLabel(occurrence, zone),
                allDay = occurrence.allDay,
                calendarName = occurrence.calendarName,
                calendarColor = occurrence.calendarColor,
                startUtc = occurrence.startUtc,
                kind = "event",
                uid = occurrence.uid,
                calendarKey = occurrence.calendarKey,
                location = occurrence.location,
                description = occurrence.description,
            )
        }

        val undated = mutableListOf<AgendaRow>()
        for (task in tasks) {
            val row = task.toAgendaRow(today)
            val day = task.dueDate
            if (day == null) {
                undated += row
                continue
            }
            if (day !in window) continue
            byDay.getOrPut(day) { mutableListOf() } += row
        }

        val sections = days.sorted().mapNotNull { day ->
            val rows = byDay[day] ?: return@mapNotNull null
            if (rows.isEmpty()) return@mapNotNull null
            rows.sortWith(compareAgendaRows)
            AgendaDay(
                date = day.toString(),
                label = dayLabel(day, today),
                rows = rows.toList(),
            )
        }
        undated.sortWith(compareBy({ it.summary.lowercase(Locale.US) }, { it.uid }))
        val total = sections.sumOf { it.rows.size }
        return AgendaList(sections = sections, undated = undated.toList(), total = total)
    }

    /** All-day first, then start instant, events before tasks; task ties by due label then summary. */
    val compareAgendaRows: Comparator<AgendaRow> = Comparator { a, b ->
        val aEvent = a.kind == "event"
        val bEvent = b.kind == "event"
        val aAllDay = aEvent && a.allDay
        val bAllDay = bEvent && b.allDay
        if (aAllDay != bAllDay) return@Comparator if (aAllDay) -1 else 1
        if (aEvent && bEvent) {
            val byStart = a.startUtc.compareTo(b.startUtc)
            if (byStart != 0) return@Comparator byStart
            val bySummary = a.summary.lowercase(Locale.US).compareTo(b.summary.lowercase(Locale.US))
            if (bySummary != 0) return@Comparator bySummary
            return@Comparator a.id.compareTo(b.id)
        }
        if (aEvent) return@Comparator -1
        if (bEvent) return@Comparator 1
        val byTime = a.timeLabel.compareTo(b.timeLabel)
        if (byTime != 0) return@Comparator byTime
        a.summary.lowercase(Locale.US).compareTo(b.summary.lowercase(Locale.US))
    }

    fun taskDueLabel(task: TaskItem, today: LocalDate): String {
        val date = task.dueDate ?: return Copy.NO_DATE
        return when (date) {
            today -> Copy.DUE_TODAY
            today.plusDays(1) -> Copy.DUE_TOMORROW
            today.minusDays(1) -> Copy.DUE_YESTERDAY
            else -> shortDateFormat.format(date)
        }
    }

    fun isTaskOverdue(task: TaskItem, today: LocalDate): Boolean =
        !task.completed && !task.cancelled && task.dueDate != null && task.dueDate.isBefore(today)

    private fun TaskItem.toAgendaRow(today: LocalDate): AgendaRow = AgendaRow(
        id = "task|$calendarKey|$uid",
        summary = summary.ifBlank { "(untitled)" },
        timeLabel = if (dueDate == null) Copy.NO_DATE else taskDueLabel(this, today),
        allDay = false,
        calendarName = calendarName,
        calendarColor = calendarColor,
        startUtc = dueDate?.atStartOfDay()?.toString().orEmpty(),
        kind = "task",
        completed = completed,
        percent = percentComplete,
        uid = uid,
        calendarKey = calendarKey,
        overdue = isTaskOverdue(this, today),
        location = location,
        description = description,
    )
}
