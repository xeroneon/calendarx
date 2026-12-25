package dev.calendarx.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max

/** Pure task ordering/filtering ported from the web's `sortTasks` / `filterTasks` (XER-307). */
object TaskOrder {
    fun filterTasks(tasks: List<TaskItem>, query: String): List<TaskItem> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return tasks
        return tasks.filter { it.summary.lowercase(Locale.US).contains(q) }
    }

    private fun group(task: TaskItem): Int = when {
        task.cancelled -> 3
        task.completed -> 2
        task.dueDate != null -> 0
        else -> 1
    }

    private fun dueKey(task: TaskItem): String {
        val day = task.dueDate ?: return ""
        return if (task.dueTime == null) "$day|" else "$day|${task.dueTime}"
    }

    /** Open first (dated by due ascending, then undated), then completed, then cancelled. */
    fun sortTasks(tasks: List<TaskItem>): List<TaskItem> {
        return tasks.sortedWith(Comparator { a, b ->
            val ga = group(a)
            val gb = group(b)
            if (ga != gb) return@Comparator ga - gb
            val da = dueKey(a)
            val db = dueKey(b)
            when {
                da.isNotEmpty() && db.isNotEmpty() -> {
                    val byDue = da.compareTo(db)
                    if (byDue != 0) byDue else a.summary.lowercase(Locale.US).compareTo(b.summary.lowercase(Locale.US))
                }
                da.isNotEmpty() -> -1
                db.isNotEmpty() -> 1
                else -> a.summary.lowercase(Locale.US).compareTo(b.summary.lowercase(Locale.US))
            }
        })
    }

    fun openTasks(tasks: List<TaskItem>): List<TaskItem> = sortTasks(tasks).filter { !it.completed && !it.cancelled }

    fun completedTasks(tasks: List<TaskItem>): List<TaskItem> = sortTasks(tasks).filter { it.completed }

    /**
     * Reminders-tab grouping: open reminders split into dated ("Scheduled") and undated
     * ("No due date"), then completed and cancelled sinks. Sorting within each group comes
     * from [sortTasks] so due order and title order stay identical to the old flat list.
     */
    fun groupReminders(tasks: List<TaskItem>): ReminderGroups {
        val sorted = sortTasks(tasks)
        val open = sorted.filter { !it.completed && !it.cancelled }
        return ReminderGroups(
            scheduled = open.filter { it.dueDate != null },
            undated = open.filter { it.dueDate == null },
            completed = sorted.filter { it.completed && !it.cancelled },
            cancelled = sorted.filter { it.cancelled },
        )
    }

    /** Apply the search box across every reminder section, keeping section order. */
    fun filterGroups(groups: ReminderGroups, query: String): ReminderGroups {
        if (query.isBlank()) return groups
        return ReminderGroups(
            scheduled = filterTasks(groups.scheduled, query),
            undated = filterTasks(groups.undated, query),
            completed = filterTasks(groups.completed, query),
            cancelled = filterTasks(groups.cancelled, query),
        )
    }

    /** First non-blank line of a reminder's note — the cadence a gap reminder is driven by. */
    fun notePreview(description: String?): String? =
        description?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

    private val EVERY_COUNT = Regex(
        """\bevery\s+(?:~|about\s+|around\s+|roughly\s+)?(\d+)(?:\s*(?:-|–|—|to)\s*(\d+))?\s*(day|week|month|year)s?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val EVERY_UNIT = Regex("""\bevery\s+(day|week|month|year)\b""", RegexOption.IGNORE_CASE)
    private val FREQUENCY_WORD = Regex("""\b(daily|weekly|monthly|yearly|annually)\b""", RegexOption.IGNORE_CASE)
    private val REPEAT_WORD = Regex("""\b(repeat(?:s|ing)?|recurring)\b""", RegexOption.IGNORE_CASE)

    /**
     * Repeating hint for a reminder. Gap reminders (VTODOs with no DUE and no RRULE) keep
     * their cadence in the note text ("Roughly every 2 weeks"), so the badge is derived
     * from DESCRIPTION: [RepeatInfo.chip] for the row badge, [RepeatInfo.detail] for Detail.
     */
    fun repeatInfo(description: String?): RepeatInfo? {
        val text = description?.replace(Regex("""\s+"""), " ")?.trim().orEmpty()
        if (text.isEmpty()) return null
        val cadence = cadenceOf(text)
        return when {
            cadence != null -> RepeatInfo(
                chip = "Repeats " + cadence.replaceFirstChar { it.lowercase(Locale.US) },
                detail = cadence,
            )
            REPEAT_WORD.containsMatchIn(text) -> RepeatInfo(chip = "Repeats", detail = "Repeats")
            else -> null
        }
    }

    private fun cadenceOf(text: String): String? {
        EVERY_COUNT.find(text)?.let { m ->
            val first = m.groupValues[1]
            val second = m.groupValues[2]
            val unit = m.groupValues[3].lowercase(Locale.US)
            val span = if (second.isNotEmpty() && second != first) "$first–$second" else first
            val plural = span.contains("–") || first != "1"
            return "Every $span ${if (plural) unit + "s" else unit}"
        }
        EVERY_UNIT.find(text)?.let { m ->
            return "Every ${m.groupValues[1].lowercase(Locale.US)}"
        }
        FREQUENCY_WORD.find(text)?.let { m ->
            return when (m.groupValues[1].lowercase(Locale.US)) {
                "daily" -> "Every day"
                "weekly" -> "Every week"
                "monthly" -> "Every month"
                else -> "Every year"
            }
        }
        return null
    }
}

/** Row badge + Detail value for a repeating reminder (see [TaskOrder.repeatInfo]). */
data class RepeatInfo(
    val chip: String,
    val detail: String,
)

/** Reminders-tab sections (pure so grouping is unit-tested, never inlined in the screen). */
data class ReminderGroups(
    val scheduled: List<TaskItem>,
    val undated: List<TaskItem>,
    val completed: List<TaskItem>,
    val cancelled: List<TaskItem>,
) {
    val openCount: Int get() = scheduled.size + undated.size
    val total: Int get() = openCount + completed.size + cancelled.size
    val isEmpty: Boolean get() = total == 0
}

data class TimeSpan(
    val id: String,
    val startMinute: Int,
    val endMinute: Int,
    val lane: Int = 0,
    val lanes: Int = 1,
)

data class DaySpan(
    val id: String,
    val uid: String,
    val calendarKey: String,
    val summary: String,
    val location: String?,
    val color: String?,
    val startMinute: Int,
    val endMinute: Int,
    val startsBeforeDay: Boolean = false,
    val continuesAfterDay: Boolean = false,
    val lane: Int = 0,
    val lanes: Int = 1,
)

data class WeekSpan(
    val id: String,
    val occurrence: AgendaOccurrence,
    val startMinute: Int,
    val endMinute: Int,
    val lane: Int = 0,
    val lanes: Int = 1,
)

data class WeekTapBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

data class TaskSpanRange(val startMinute: Int, val endMinute: Int)

/**
 * Time-grid geometry (design §4.3–§4.4 / §10): Day hour = 52 dp, Week hour = 44 dp,
 * Day origin 07:30 (450), Week origin 07:00 (420), tap-create = 30 min snapped to 15,
 * Day spans draw at max(actual, 32 dp); Week spans floor at 16 dp so a title line still reads.
 */
object SpanModel {
    const val DAY_MINUTES = 1440
    const val DAY_HOUR_DP = 52
    const val WEEK_HOUR_DP = 44
    const val DAY_ORIGIN_MINUTES = 450
    const val WEEK_ORIGIN_MINUTES = 420
    const val DAY_MIN_SPAN_DP = 32
    /** Week spans have 45 dp columns but still carry a title: floor short events at one readable line. */
    const val WEEK_MIN_SPAN_DP = 16
    const val WEEK_TITLE_MIN_HEIGHT_DP = 14
    const val WEEK_TIME_MIN_HEIGHT_DP = 28
    const val SNAP_MINUTES = 15
    const val TAP_CREATE_MINUTES = 30

    fun minutesOfDay(hour: Int, minute: Int): Int = hour * 60 + minute

    fun heightFor(minutes: Int, hourDp: Int): Float =
        max(0, minutes) * hourDp / 60f

    /** Day view draws every span at least 32 dp tall (a 15-min event would be 13 dp). */
    fun drawnHeightFor(minutes: Int, hourDp: Int = DAY_HOUR_DP, minHeightDp: Int = 0): Float =
        max(heightFor(minutes, hourDp), minHeightDp.toFloat())

    fun topFor(minuteOfDay: Int, originMinutes: Int, hourDp: Int): Float =
        (minuteOfDay - originMinutes) * hourDp / 60f

    /** Scroll offset that puts the origin hour at the top of a 24-hour grid. */
    fun originOffsetFor(originMinutes: Int, hourDp: Int): Float =
        originMinutes * hourDp / 60f

    /**
     * Content y (dp) for a clock minute on a 24-hour grid whose content starts at 00:00.
     * `topFor` is the offset from the scrolled origin; adding that scroll offset gives the
     * coordinate the Canvas and every positioned child share. Spans and grid rules both use
     * this space so an m-minute span sits on the grid rule of its own clock hour.
     */
    fun contentTopFor(minuteOfDay: Int, originMinutes: Int, hourDp: Int): Float =
        originOffsetFor(originMinutes, hourDp) + topFor(minuteOfDay, originMinutes, hourDp)

    /** Grid rule y (dp) for clock [hour], in the same 24-hour content space as [contentTopFor]. */
    fun gridLineTopFor(hour: Int, originMinutes: Int, hourDp: Int): Float =
        contentTopFor(hour * 60, originMinutes, hourDp)

    fun weekDrawnHeightFor(minutes: Int): Float =
        max(heightFor(minutes, WEEK_HOUR_DP), WEEK_MIN_SPAN_DP.toFloat())

    /**
     * Index of the Week span under a tap at ([x], [y]) dp in grid content coordinates.
     * An exact visual-body hit always wins; otherwise a hit inside the vertical touch slop
     * (centred on the span, [touchDp] tall) picks the span whose centre is nearest. The
     * horizontal range is never widened, so slop cannot bleed into a neighbouring lane or day.
     */
    fun weekTapTarget(boxes: List<WeekTapBox>, x: Float, y: Float, touchDp: Float = 48f): Int? {
        boxes.forEachIndexed { index, box ->
            if (x >= box.left && x <= box.left + box.width && y >= box.top && y <= box.top + box.height) {
                return index
            }
        }
        var best: Int? = null
        var bestDistance = Float.MAX_VALUE
        boxes.forEachIndexed { index, box ->
            if (x < box.left || x > box.left + box.width) return@forEachIndexed
            val center = box.top + box.height / 2f
            val half = max(box.height, touchDp) / 2f
            if (y < center - half || y > center + half) return@forEachIndexed
            val distance = kotlin.math.abs(y - center)
            if (distance < bestDistance) {
                best = index
                bestDistance = distance
            }
        }
        return best
    }

    fun snapTo15(minuteOfDay: Int): Int {
        val clamped = minuteOfDay.coerceIn(0, DAY_MINUTES - SNAP_MINUTES)
        val rounded = ((clamped + SNAP_MINUTES / 2) / SNAP_MINUTES) * SNAP_MINUTES
        return rounded.coerceAtMost(DAY_MINUTES - SNAP_MINUTES)
    }

    fun tapCreateRange(minuteOfDay: Int): TaskSpanRange {
        val start = snapTo15(minuteOfDay)
        return TaskSpanRange(start, minOf(DAY_MINUTES, start + TAP_CREATE_MINUTES))
    }

    /** Local minutes from midnight of an occurrence start, or null when unparseable. */
    fun localStartMinute(occurrence: AgendaOccurrence, zone: ZoneId): Int? {
        if (occurrence.allDay) return null
        val instant = runCatching { Instant.parse(occurrence.startUtc) }.getOrNull()
            ?: return Agenda.parseLocalTime(occurrence.startLocal)?.let { it.hour * 60 + it.minute }
        val local = instant.atZone(zone).toLocalTime()
        return local.hour * 60 + local.minute
    }

    /** Duration in minutes from an occurrence's UTC pair, defaulting to 60 when missing/invalid. */
    fun durationMinutes(occurrence: AgendaOccurrence): Int {
        val start = runCatching { Instant.parse(occurrence.startUtc) }.getOrNull()
        val end = runCatching { Instant.parse(occurrence.endUtc) }.getOrNull()
        if (start == null || end == null || !end.isAfter(start)) return 60
        val minutes = (end.epochSecond - start.epochSecond) / 60
        return minutes.toInt().coerceAtLeast(1)
    }

    /**
     * Lane assignment for overlapping spans (same track), matching web `stackSpans`:
     * touching spans do not overlap, each span takes the first free lane, and every span in
     * a connected overlap cluster receives the cluster's lane count.
     */
    fun stackSpans(spans: List<TimeSpan>): List<TimeSpan> {
        if (spans.isEmpty()) return emptyList()
        val sorted = spans.sortedWith(compareBy({ it.startMinute }, { it.endMinute }, { it.id }))
        val laneEnds = mutableListOf<Int>()
        val assigned = sorted.map { span ->
            val free = laneEnds.indexOfFirst { it <= span.startMinute }
            val lane = if (free >= 0) free else laneEnds.size
            if (free >= 0) laneEnds[free] = span.endMinute else laneEnds.add(span.endMinute)
            span.copy(lane = lane)
        }
        // Connected clusters determine the lane count each span reports.
        val result = assigned.toMutableList()
        var clusterStart = 0
        while (clusterStart < result.size) {
            var clusterEnd = result[clusterStart].endMinute
            var maxLane = result[clusterStart].lane
            var end = clusterStart + 1
            while (end < result.size && result[end].startMinute < clusterEnd) {
                clusterEnd = max(clusterEnd, result[end].endMinute)
                maxLane = max(maxLane, result[end].lane)
                end++
            }
            val lanes = maxLane + 1
            for (i in clusterStart until end) result[i] = result[i].copy(lanes = lanes)
            clusterStart = end
        }
        return result
    }

    /** Build Week-view timed spans for one day in the screen's [zone], with overlap lanes. */
    fun weekSpans(occurrences: List<AgendaOccurrence>, zone: ZoneId): List<WeekSpan> {
        val timed = occurrences.mapNotNull { occurrence ->
            if (occurrence.allDay) return@mapNotNull null
            val start = localStartMinute(occurrence, zone) ?: return@mapNotNull null
            val duration = durationMinutes(occurrence)
            val end = (start + duration).coerceAtMost(DAY_MINUTES)
            WeekSpan(
                id = "${occurrence.calendarKey}|${occurrence.uid}|${occurrence.startLocal}|${occurrence.startUtc}",
                occurrence = occurrence,
                startMinute = start,
                endMinute = max(end, start + 1),
            )
        }
        val withLanes = stackSpans(timed.map {
            TimeSpan(it.id, it.startMinute, it.endMinute)
        }).associateBy { it.id }
        return timed.map { span ->
            val lane = withLanes[span.id]
            span.copy(lane = lane?.lane ?: 0, lanes = lane?.lanes ?: 1)
        }.sortedWith(compareBy({ it.startMinute }, { it.lane }, { it.occurrence.summary }))
    }

    /** Build Day-view spans for a single local date (cross-midnight tails split). */
    fun daySpans(
        occurrences: List<AgendaOccurrence>,
        date: LocalDate,
        zone: ZoneId,
    ): List<DaySpan> {
        val out = mutableListOf<DaySpan>()
        for (occurrence in occurrences) {
            if (occurrence.allDay) continue
            val startInstant = runCatching { Instant.parse(occurrence.startUtc) }.getOrNull() ?: continue
            val endInstant = runCatching { Instant.parse(occurrence.endUtc) }.getOrNull() ?: startInstant
            val startLocal = startInstant.atZone(zone)
            val endLocal = endInstant.atZone(zone)
            val dayStart = date.atStartOfDay(zone)
            val dayEnd = date.plusDays(1).atStartOfDay(zone)
            if (!startLocal.isBefore(dayEnd) || !endLocal.isAfter(dayStart)) continue
            val startMin = if (startLocal.isBefore(dayStart)) 0 else startLocal.hour * 60 + startLocal.minute
            val rawEnd = if (!endLocal.isBefore(dayEnd)) DAY_MINUTES else endLocal.hour * 60 + endLocal.minute
            val endMin = max(rawEnd, startMin + 1).coerceAtMost(DAY_MINUTES)
            out += DaySpan(
                id = "${occurrence.calendarKey}|${occurrence.uid}|${occurrence.startLocal}|${occurrence.startUtc}",
                uid = occurrence.uid,
                calendarKey = occurrence.calendarKey,
                summary = occurrence.summary.ifBlank { "(untitled)" },
                location = occurrence.location,
                color = occurrence.calendarColor,
                startMinute = startMin,
                endMinute = endMin,
                startsBeforeDay = startLocal.isBefore(dayStart),
                continuesAfterDay = endLocal.isAfter(dayEnd),
            )
        }
        val withLanes = stackSpans(out.map {
            TimeSpan(it.id, it.startMinute, it.endMinute)
        }).associateBy { it.id }
        return out.map { span ->
            val lane = withLanes[span.id]
            span.copy(lane = lane?.lane ?: 0, lanes = lane?.lanes ?: 1)
        }.sortedWith(compareBy({ it.startMinute }, { it.lane }, { it.summary }))
    }
}
