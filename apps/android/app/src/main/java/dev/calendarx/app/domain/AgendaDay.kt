package dev.calendarx.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * Pure single-day model for the Agenda tab (XER-910 `calendarx-agenda-day-design` §3.2).
 * No `android.*` so every rule below is JVM-tested.
 */
data class DayItem(
    val id: String,
    val uid: String,
    val calendarKey: String,
    val calendarName: String,
    val calendarColor: String?,
    val title: String,
    val lifted: Boolean = false,
)

data class DayBlock(
    val id: String,
    val uid: String,
    val calendarKey: String,
    val calendarName: String,
    val calendarColor: String?,
    val title: String,
    val location: String?,
    val startMin: Int,
    val endMin: Int,
    val startsBeforeDay: Boolean,
    val continuesAfterDay: Boolean,
    val liftedToAllDay: Boolean = false,
) {
    val durationMin: Int get() = endMin - startMin
}

data class DayReminder(
    val id: String,
    val uid: String,
    val calendarKey: String,
    val calendarName: String,
    val calendarColor: String?,
    val title: String,
    val dueMinute: Int?,
    val completed: Boolean,
)

data class DayAgenda(

    val date: LocalDate,
    val allDay: List<DayItem>,
    val reminders: List<DayReminder>,
    val blocks: List<DayBlock>,
    val reminderOverflow: Int,
) {
    val isCompletelyEmpty: Boolean
        get() = allDay.isEmpty() && reminders.isEmpty() && blocks.isEmpty()

    companion object {

        const val DAY_MINUTES = 1440

        /** `CxDims.agendaBlockFloor` / `agendaBlockGap` in dp. */
        const val BLOCK_FLOOR = 32
        const val BLOCK_GAP = 2
        const val REMINDER_MAX = 2

        // ── Build ────────────────────────────────────────────────────────────────

        fun build(
            occurrences: List<AgendaOccurrence>,
            tasks: List<TaskItem>,
            date: LocalDate,
            zone: ZoneId,
        ): DayAgenda {
            val dayStart = date.atStartOfDay(zone).toInstant()
            val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant()
            val allDay = mutableListOf<DayItem>()
            val blocks = mutableListOf<DayBlock>()

            for (occ in occurrences) {
                val title = occ.summary.ifBlank { "(untitled)" }
                val id = "${occ.calendarKey}|${occ.uid}|${occ.startLocal}|${occ.startUtc}"
                if (occ.allDay) {
                    if (allDayCovers(occ, date, zone)) {
                        allDay += DayItem(
                            id = id,
                            uid = occ.uid,
                            calendarKey = occ.calendarKey,
                            calendarName = occ.calendarName,
                            calendarColor = occ.calendarColor,
                            title = title,
                        )
                    }
                    continue
                }
                val start = runCatching { Instant.parse(occ.startUtc) }.getOrNull() ?: continue
                val end = runCatching { Instant.parse(occ.endUtc) }.getOrNull() ?: continue
                if (!end.isAfter(start)) continue
                if (end <= dayStart || start >= dayEnd) continue
                val startMin = if (start <= dayStart) 0 else {
                    Duration.between(dayStart, start).toMinutes().coerceAtMost(DAY_MINUTES.toLong()).toInt()
                }
                val endMin = if (end >= dayEnd) DAY_MINUTES else {
                    Duration.between(dayStart, end).toMinutes().coerceAtLeast(0L).toInt()
                }
                if (endMin <= startMin) continue
                val startsBeforeDay = start < dayStart
                val continuesAfterDay = end > dayEnd
                if (startMin == 0 && endMin == DAY_MINUTES) {
                    // A whole-day timed span would own the whole timeline: it is lifted into the strip.
                    allDay += DayItem(
                        id = id,
                        uid = occ.uid,
                        calendarKey = occ.calendarKey,
                        calendarName = occ.calendarName,
                        calendarColor = occ.calendarColor,
                        title = title,
                        lifted = true,
                    )
                    continue
                }
                blocks += DayBlock(
                    id = id,
                    uid = occ.uid,
                    calendarKey = occ.calendarKey,
                    calendarName = occ.calendarName,
                    calendarColor = occ.calendarColor,
                    title = title,
                    location = occ.location?.takeIf { it.isNotBlank() },
                    startMin = startMin,
                    endMin = endMin,
                    startsBeforeDay = startsBeforeDay,
                    continuesAfterDay = continuesAfterDay,
                    liftedToAllDay = false,
                )
            }

            val sortedBlocks = blocks.sortedWith(blockOrder())

            val dayReminders = tasks
                .asSequence()
                .filter { !it.cancelled && it.dueDate == date }
                .map { task ->
                    DayReminder(
                        id = "${task.calendarKey}|${task.uid}|${task.dueDate}",
                        uid = task.uid,
                        calendarKey = task.calendarKey,
                        calendarName = task.calendarName,
                        calendarColor = task.calendarColor,
                        title = task.summary.ifBlank { Copy.UNTITLED_TASK },
                        dueMinute = parseDueMinute(task.dueTime),
                        completed = task.completed,
                    )
                }
                .toList()
            val open = dayReminders.filter { !it.completed }
            val openTimed = open.filter { it.dueMinute != null }
                .sortedWith(compareBy<DayReminder>({ it.dueMinute }, { it.title.lowercase() }, { it.id }))
            val openUntimed = open.filter { it.dueMinute == null }
                .sortedWith(compareBy({ it.title.lowercase() }, { it.id }))
            val completed = dayReminders.filter { it.completed }
                .sortedWith(compareBy({ it.title.lowercase() }, { it.id }))
            val reminders = openTimed + openUntimed + completed

            return DayAgenda(
                date = date,
                allDay = allDay,
                reminders = reminders,
                blocks = sortedBlocks,
                reminderOverflow = max(0, reminders.size - REMINDER_MAX),
            )
        }

        private fun blockOrder(): Comparator<DayBlock> =
            compareBy<DayBlock>({ it.startMin }, { -(it.endMin - it.startMin) }, { it.title.lowercase() }, { it.id })

        private fun allDayCovers(occ: AgendaOccurrence, date: LocalDate, zone: ZoneId): Boolean {
            val startDate = Agenda.parseLocalDate(occ.startLocal)
            if (startDate == date) return true
            val start = runCatching { Instant.parse(occ.startUtc) }.getOrNull() ?: return false
            val end = runCatching { Instant.parse(occ.endUtc) }.getOrNull() ?: return false
            if (!end.isAfter(start)) return false
            val from = start.atZone(zone).toLocalDate()
            // All-day DTEND is exclusive midnight; include every local day in [from, until).
            val until = end.atZone(zone).toLocalDate()
            return !date.isBefore(from) && date.isBefore(until)
        }

        private fun parseDueMinute(raw: String?): Int? {
            val match = Regex("""^\s*(\d{1,2}):(\d{2})""").find(raw ?: return null) ?: return null
            val hour = match.groupValues[1].toIntOrNull() ?: return null
            val minute = match.groupValues[2].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return hour * 60 + minute
        }

        // ── Layout (§3.4) ────────────────────────────────────────────────────────

        fun layoutTimeline(
            T: Int,
            durations: List<Int>,
            gap: Int = BLOCK_GAP,
            floor: Int = BLOCK_FLOOR,
        ): DayTimelineLayout {
            val n = durations.size
            if (n == 0) {
                val h = max(0, T)
                return DayTimelineLayout(emptyList(), emptyList(), h, false, h)
            }
            val gapDp = if (n <= 1) 0 else gap
            val body = T - gapDp * (n - 1)
            val heights = durations.map { d ->
                val raw = Math.floorDiv(body.toLong() * d, 1440L).toInt()
                max(floor, raw)
            }
            val tops = ArrayList<Int>(n)
            var y = 0
            for (h in heights) {
                tops += y
                y += h + gapDp
            }
            val stack = y - gapDp
            val scrolls = stack > T
            val leftover = if (scrolls) 0 else max(0, T - stack)
            val contentHeight = if (scrolls) stack else max(max(0, T), stack)
            return DayTimelineLayout(heights, tops, leftover, scrolls, contentHeight)
        }

        // ── Block tiers (§3.5) ──────────────────────────────────────────────────

        fun tierFor(heightDp: Int, fontScale: Float = 1f): DayBlockTier {
            val effective = heightDp / fontScale.coerceAtLeast(0.01f)
            return when {
                effective < 44f -> DayBlockTier.ONE_LINE
                effective < 60f -> DayBlockTier.TWO_LINE
                else -> DayBlockTier.THREE_LINE
            }
        }

        // ── Hit testing (§5.2) ──────────────────────────────────────────────────

        /**
         * Nearest-centre bands over the stack. Horizontal extent is checked by the caller.
         * The last band is closed at the top edge of the +12 dp tail so `y = centre + h/2 + 12`
         * still hits the last block (the design's vector: 304 → 6, 305 → null).
         */
        fun blockAt(layout: DayTimelineLayout, y: Float): Int? {
            val n = layout.heights.size
            if (n == 0) return null
            val centres = FloatArray(n) { i -> layout.tops[i] + layout.heights[i] / 2f }
            val bandTops = FloatArray(n)
            val bandBots = FloatArray(n)
            bandTops[0] = 0f
            for (i in 1 until n) bandTops[i] = (centres[i - 1] + centres[i]) / 2f
            for (i in 0 until n - 1) bandBots[i] = (centres[i] + centres[i + 1]) / 2f
            bandBots[n - 1] = centres[n - 1] + layout.heights[n - 1] / 2f + 12f
            for (i in 0 until n) {
                if (i == n - 1) {
                    if (y >= bandTops[i] && y <= bandBots[i]) return i
                } else if (y >= bandTops[i] && y < bandBots[i]) {
                    return i
                }
            }
            return null
        }

        // ── Unscheduled time (§3.4) ─────────────────────────────────────────────

        fun unscheduledMinutes(intervals: List<Pair<Int, Int>>): Int {
            val clamped = intervals
                .map { (s, e) -> s.coerceIn(0, DAY_MINUTES) to e.coerceIn(0, DAY_MINUTES) }
                .filter { it.second > it.first }
                .sortedBy { it.first }
            var covered = 0
            var curStart = -1
            var curEnd = -1
            for ((s, e) in clamped) {
                if (curStart < 0) {
                    curStart = s
                    curEnd = e
                } else if (s <= curEnd) {
                    curEnd = max(curEnd, e)
                } else {
                    covered += curEnd - curStart
                    curStart = s
                    curEnd = e
                }
            }
            if (curStart >= 0) covered += curEnd - curStart
            return max(0, DAY_MINUTES - covered)
        }

        // ── Time labels (§3.5) ──────────────────────────────────────────────────

        private fun halfDay(minute: Int): Int = if (minute >= 720 && minute < 1440) 1 else 0

        private fun hour12(minute: Int, locale: Locale): Pair<String, String> {
            val hour = (minute / 60).coerceIn(0, 24)
            val min = minute % 60
            val pm = hour >= 12 && hour < 24
            val symbols = java.text.DateFormatSymbols(locale)
            val amPm = symbols.amPmStrings
            val suffix = (if (pm) amPm.getOrNull(1) else amPm.getOrNull(0))?.takeIf { it.isNotBlank() }
                ?: (if (pm) "PM" else "AM")
            var h = hour % 12
            if (h == 0) h = 12
            return "%d:%02d".format(Locale.US, h, min) to suffix
        }

        fun formatTimeLabel(
            startMin: Int,
            endMin: Int,
            is24: Boolean,
            locale: Locale = Locale.getDefault(),
        ): String {
            val end = if (endMin <= startMin) startMin else endMin
            if (is24) {
                return "%02d:%02d–%02d:%02d".format(Locale.US, startMin / 60, startMin % 60, end / 60, end % 60)
            }
            val (startText, startSuffix) = hour12(startMin, locale)
            val (endText, endSuffix) = hour12(end, locale)
            return if (halfDay(startMin) == halfDay(end)) {
                "$startText – $endText $endSuffix"
            } else {
                "$startText $startSuffix – $endText $endSuffix"
            }
        }

        fun tierOneTimeLabel(
            startMin: Int,
            endMin: Int,
            is24: Boolean,
            locale: Locale = Locale.getDefault(),
        ): String {
            val range = formatTimeLabel(startMin, endMin, is24, locale)
            if (range.length <= 11) return range
            return if (is24) {
                "%02d:%02d".format(Locale.US, startMin / 60, startMin % 60)
            } else {
                val (text, suffix) = hour12(startMin, locale)
                "$text $suffix"
            }
        }

        fun spokenTime(minute: Int, is24: Boolean, locale: Locale = Locale.getDefault()): String {
            if (minute >= DAY_MINUTES) return "midnight"
            if (is24) return "%02d:%02d".format(Locale.US, minute / 60, minute % 60)
            val (text, suffix) = hour12(minute, locale)
            return "$text $suffix"
        }

        fun secondaryText(block: DayBlock): String = when {
            block.startsBeforeDay -> "Continues from yesterday"
            block.continuesAfterDay -> "Continues tomorrow"
            !block.location.isNullOrBlank() -> block.location!!
            else -> block.calendarName
        }

        fun blockA11yLabel(block: DayBlock, is24: Boolean, locale: Locale = Locale.getDefault()): String {
            val start = spokenTime(block.startMin, is24, locale)
            val end = spokenTime(block.endMin, is24, locale)
            val secondary = block.location?.takeIf { it.isNotBlank() } ?: block.calendarName
            val parts = ArrayList<String>()
            if (block.startsBeforeDay) parts += "Continues from yesterday"
            parts += block.title
            parts += "$start to $end"
            parts += secondary
            if (block.continuesAfterDay) parts += "Continues tomorrow"
            return parts.joinToString(", ") + ". Event"
        }

        // ── Day switcher helpers (§2) ───────────────────────────────────────────

        const val SEGMENT_YESTERDAY = 1
        const val SEGMENT_TODAY = 2
        const val SEGMENT_TOMORROW = 3
        const val SEGMENT_DATE = 4

        fun selectedSegment(viewed: LocalDate, today: LocalDate): Int = when (viewed) {
            today.minusDays(1) -> SEGMENT_YESTERDAY
            today -> SEGMENT_TODAY
            today.plusDays(1) -> SEGMENT_TOMORROW
            else -> SEGMENT_DATE
        }

        /** Target date for segments 1–3. */
        fun segmentDate(segment: Int, today: LocalDate): LocalDate? = when (segment) {
            SEGMENT_YESTERDAY -> today.minusDays(1)
            SEGMENT_TODAY -> today
            SEGMENT_TOMORROW -> today.plusDays(1)
            else -> null
        }

        fun previousDay(viewed: LocalDate): LocalDate = viewed.minusDays(1)
        fun nextDay(viewed: LocalDate): LocalDate = viewed.plusDays(1)

        fun dayDateLabel(date: LocalDate, locale: Locale = Locale.getDefault()): String =
            DateTimeFormatter.ofPattern("EEE d MMM", locale).format(date)

        fun fullDateLabel(date: LocalDate, locale: Locale = Locale.getDefault()): String =
            DateTimeFormatter.ofPattern("EEEE d MMMM", locale).format(date)

        fun switcherLabels(
            viewed: LocalDate,
            today: LocalDate,
            locale: Locale = Locale.getDefault(),
        ): List<String> = listOf(
            Copy.AGENDA_YESTERDAY,
            Copy.AGENDA_TODAY,
            Copy.AGENDA_TOMORROW,
            dayDateLabel(viewed, locale),
        )

        /** Accessibility content description per segment (§6). */
        fun segmentDescription(
            segment: Int,
            viewed: LocalDate,
            today: LocalDate,
            locale: Locale = Locale.getDefault(),
        ): String = when (segment) {
            SEGMENT_YESTERDAY -> "Yesterday, ${fullDateLabel(today.minusDays(1), locale)}"
            SEGMENT_TODAY -> "Today, ${fullDateLabel(today, locale)}"
            SEGMENT_TOMORROW -> "Tomorrow, ${fullDateLabel(today.plusDays(1), locale)}"
            else -> "Choose a date. Showing ${fullDateLabel(viewed, locale)}"
        }

        // ── Read-state mapping (§4.2) ───────────────────────────────────────────

        /**
         * Maps the sync slot state + day-scoped window to Agenda content. The slot is
         * always called with `visibleInWindow = true` / `rowCount = 1`, so `ReadState.Empty`
         * is never produced; if passed, it behaves like Loaded.
         */
        fun dayContentFor(
            slotState: ReadState,
            hasCache: Boolean,
            inWindow: Boolean,
            day: DayAgenda,
        ): DayContent = when (slotState) {
            ReadState.Loading -> DayContent.Loading
            is ReadState.Failed -> when {
                !hasCache -> DayContent.FailedCold
                !inWindow -> DayContent.OutOfWindow(offline = false)
                day.isCompletelyEmpty -> DayContent.Empty
                else -> DayContent.Day(day)
            }
            is ReadState.Offline -> when {
                !hasCache -> DayContent.FailedCold
                !inWindow -> DayContent.OutOfWindow(offline = true)
                day.isCompletelyEmpty -> DayContent.Empty
                else -> DayContent.Day(day)
            }
            ReadState.Loaded, ReadState.Empty -> when {
                !inWindow -> DayContent.OutOfWindow(offline = false)
                day.isCompletelyEmpty -> DayContent.Empty
                else -> DayContent.Day(day)
            }
        }

        /** Live announcement for the timeline root (§6). */
        fun dayAnnouncement(day: DayAgenda, locale: Locale = Locale.getDefault()): String {
            val events = day.blocks.size
            val reminders = day.reminders.size
            return "Showing ${fullDateLabel(day.date, locale)}, $events ${if (events == 1) "event" else "events"}, $reminders ${if (reminders == 1) "reminder" else "reminders"}"
        }
    }
}

enum class DayBlockTier { ONE_LINE, TWO_LINE, THREE_LINE }

data class DayTimelineLayout(
    val heights: List<Int>,
    val tops: List<Int>,
    val leftover: Int,
    val scrolls: Boolean,
    val contentHeight: Int,
)

/** Content decision for the Agenda read slot (§4.2). */
sealed interface DayContent {
    data object Loading : DayContent
    data object FailedCold : DayContent
    data class OutOfWindow(val offline: Boolean) : DayContent
    data object Empty : DayContent
    data class Day(val day: DayAgenda) : DayContent
}
