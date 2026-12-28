package dev.calendarx.app.domain

import dev.calendarx.app.data.api.AlarmDto
import dev.calendarx.app.data.api.AttendeeDto
import dev.calendarx.app.data.api.ByDayDto
import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.GeoDto
import dev.calendarx.app.data.api.HmsDto
import dev.calendarx.app.data.api.RecurrenceDto
import dev.calendarx.app.data.api.YmdDto
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Recurrence choices offered by the editor (`RECUR_FREQS` in web `lib/calendar.ts`). */
enum class RecurChoice(val wire: String?, val label: String, val unit: String) {
    NONE(null, "Does not repeat", ""),
    DAILY("DAILY", "Daily", "day"),
    WEEKLY("WEEKLY", "Weekly", "week"),
    MONTHLY("MONTHLY", "Monthly", "month"),
    YEARLY("YEARLY", "Yearly", "year");

    fun unitLabel(interval: Int): String = if (interval == 1) unit else unit + "s"
}

data class AlarmPreset(val minutes: Int, val label: String)

data class FieldErrors(val title: String? = null, val date: String? = null, val geo: String? = null) {
    val hasErrors: Boolean get() = title != null || date != null || geo != null
}

/** What opened the editor (new item, tapped slot, or an existing item/occurrence). */
data class EditorTarget(
    val kind: String,
    val calendarKey: String? = null,
    val item: CalendarItemDto? = null,
    val date: LocalDate? = null,
    val startMinute: Int? = null,
    val durationMinutes: Int? = null,
    val occurrenceStart: CalTimeDto? = null,
    val prefilledTitle: String? = null,
    /** Restores an unsaved draft after a failed optimistic write. */
    val restoredDraft: EditorDraft? = null,
) {
    val isEdit: Boolean get() = item != null
    val uid: String? get() = item?.uid
}

/** Every content field of the editor form; no `android.*` so JVM tests drive the same state. */
data class EditorDraft(
    val kind: String,
    val calendarKey: String?,
    val title: String,
    val allDay: Boolean,
    val date: LocalDate?,
    val time: LocalTime,
    val durationMinutes: Int,
    val completed: Boolean,
    val location: String,
    val attendeesText: String,
    val description: String,
    val freq: RecurChoice,
    val interval: Int,
    val byday: Set<String>,
    val alarms: Set<Int>,
    val scopeThis: Boolean,
    val occurrenceStart: CalTimeDto?,
    val existingUid: String?,
    /** Geofence carried with the event; proximity alarms arrive/depart need one. */
    val geo: GeoDto? = null,
    val arrive: Boolean = false,
    val depart: Boolean = false,
) {
    val isTask: Boolean get() = kind == "task"
    val isEdit: Boolean get() = existingUid != null
    val canChooseScope: Boolean
        get() = !isTask && freq != RecurChoice.NONE && occurrenceStart != null && isEdit
}

data class WriteFailure(val title: String, val body: String, val offline: Boolean)

/** Editor state including transient save/delete status. Failure never discards the draft. */
data class EditorSession(
    val draft: EditorDraft,
    val initialDraft: EditorDraft,
    val saving: Boolean = false,
    val failure: WriteFailure? = null,
    val titleError: String? = null,
    val dateError: String? = null,
    val geoError: String? = null,
    val deleting: Boolean = false,
    val deleteError: String? = null,
    val deleteTarget: Boolean = false,
    val discardPrompt: Boolean = false,
) {
    val dirty: Boolean get() = draft != initialDraft
    val hasBlockingError: Boolean get() = titleError != null || dateError != null || geoError != null
}

/** Fields the server accepts on create/patch, derived from the editor form. */
data class WriteFields(
    val kind: String,
    val summary: String,
    val description: String,
    val location: String,
    val attendees: List<AttendeeDto>?,
    val alarms: List<AlarmDto>?,
    val recurrence: RecurrenceDto?,
    val clearRecurrence: Boolean,
    val dtstart: CalTimeDto?,
    val due: CalTimeDto?,
    /** PATCH must send an explicit `due: null` so the stored due date is removed. */
    val clearDue: Boolean,
    val duration: String?,
    val status: String?,
    val percentComplete: Int?,
    val clearCompleted: Boolean,
    val scope: String?,
    val occurrenceStart: CalTimeDto?,
    val geo: GeoDto? = null,
    /** PATCH sends an explicit `geo: null` when the geofence is removed. */
    val clearGeo: Boolean = false,
)

/**
 * Pure editor rules: initial state from an existing item, validation, date/time math,
 * recurrence/alarm/attendee encoding, the write payload, and state transitions after a
 * failed write. Mirrors web `ItemDialog.tsx` + `lib/calendar.ts` semantics.
 */
object EditorRules {
    val DURATION_OPTIONS = listOf(15, 30, 45, 60, 90, 120, 180)

    val WEEKDAYS = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")

    val ALARM_PRESETS = listOf(
        AlarmPreset(0, "At time of event"),
        AlarmPreset(5, "5 minutes before"),
        AlarmPreset(15, "15 minutes before"),
        AlarmPreset(30, "30 minutes before"),
        AlarmPreset(60, "1 hour before"),
        AlarmPreset(120, "2 hours before"),
        AlarmPreset(1440, "1 day before"),
    )

    fun durationLabel(minutes: Int, allDay: Boolean): String = when {
        allDay -> Copy.ALL_DAY
        minutes == 15 -> "15 min"
        minutes == 30 -> "30 min"
        minutes == 45 -> "45 min"
        minutes == 60 -> "1 hour"
        minutes == 90 -> "1.5 hours"
        minutes == 120 -> "2 hours"
        minutes == 180 -> "3 hours"
        minutes % 60 == 0 -> "${minutes / 60} hours"
        else -> "$minutes min"
    }

    fun durationSummary(start: LocalTime, minutes: Int, allDay: Boolean): String {
        if (allDay) return Copy.ALL_DAY
        return "${durationLabel(minutes, false)} · ends ${endTimeLabel(start, minutes)}"
    }

    fun endTimeLabel(start: LocalTime, minutes: Int): String {
        val total = (start.hour * 60 + start.minute + minutes) % 1440
        return "%02d:%02d".format(Locale.US, total / 60, total % 60)
    }

    fun formatTime(time: LocalTime): String = "%02d:%02d".format(Locale.US, time.hour, time.minute)

    fun parseTime(text: String): LocalTime? {
        val m = Regex("""^(\d{1,2}):(\d{2})$""").find(text.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return LocalTime.of(h, min)
    }

    fun dateLabel(date: LocalDate?): String =
        date?.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)) ?: ""

    /** All-day → RFC DATE; timed → UTC DATE-TIME of the absolute instant (web XER-332 fix). */
    fun calTimeFromInputs(allDay: Boolean, date: LocalDate?, time: LocalTime?, zone: ZoneId): CalTimeDto? {
        if (date == null) return null
        if (allDay) {
            return CalTimeDto("date", YmdDto(date.year, date.monthValue, date.dayOfMonth), null, null)
        }
        val t = time ?: return null
        val utc = date.atTime(t).atZone(zone).withZoneSameInstant(ZoneOffset.UTC)
        return CalTimeDto(
            kind = "utc",
            date = YmdDto(utc.year, utc.monthValue, utc.dayOfMonth),
            time = HmsDto(utc.hour, utc.minute, utc.second),
            tzid = null,
        )
    }

    /** Local (date, time) of a CalTime in [zone]; time is null for an all-day DATE. */
    fun toLocal(cal: CalTimeDto?, zone: ZoneId): Pair<LocalDate, LocalTime?>? {
        val date = cal?.date?.let {
            runCatching { LocalDate.of(it.year, it.month, it.day) }.getOrNull()
        } ?: return null
        return when (cal.kind) {
            "date" -> date to null
            "utc" -> {
                val t = cal.time ?: return null
                val instant = LocalDateTime.of(
                    date,
                    LocalTime.of(t.hour.coerceIn(0, 23), t.minute.coerceIn(0, 59), t.second.coerceIn(0, 59)),
                ).toInstant(ZoneOffset.UTC)
                val local = instant.atZone(zone)
                local.toLocalDate() to local.toLocalTime()
            }
            else -> {
                val t = cal.time ?: return null
                date to LocalTime.of(t.hour.coerceIn(0, 23), t.minute.coerceIn(0, 59))
            }
        }
    }

    /** Minutes from the RFC 5545 duration string `PT1H30M` / `P1D`. */
    fun parseDurationMinutes(iso: String?): Int? {
        if (iso.isNullOrBlank()) return null
        val m = Regex("""^P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""")
            .matchEntire(iso.trim()) ?: return null
        val weeks = m.groupValues[1].toIntOrNull() ?: 0
        val days = m.groupValues[2].toIntOrNull() ?: 0
        val hours = m.groupValues[3].toIntOrNull() ?: 0
        val mins = m.groupValues[4].toIntOrNull() ?: 0
        val secs = m.groupValues[5].toIntOrNull() ?: 0
        val total = (weeks * 7 + days) * 1440 + hours * 60 + mins + if (secs >= 30) 1 else 0
        return total.takeIf { it > 0 }
    }

    fun durationFromMinutes(minutes: Int, allDay: Boolean): String {
        val mins = maxOf(15, minutes.coerceAtMost(1440 * 7))
        return if (allDay) "P${maxOf(1, mins / 1440)}D" else "PT${mins}M"
    }

    fun itemDurationMinutes(item: CalendarItemDto?, zone: ZoneId): Int {
        if (item == null) return 60
        parseDurationMinutes(item.duration)?.let { return it }
        if (item.kind == "event" && item.dtstart != null && item.dtend != null) {
            val s = toInstant(item.dtstart, zone)
            val e = toInstant(item.dtend, zone)
            if (s != null && e != null && e > s) return ((e - s) / 60_000).toInt().coerceAtLeast(15)
        }
        return 60
    }

    private fun toInstant(cal: CalTimeDto, zone: ZoneId): Long? {
        val date = cal.date?.let { runCatching { LocalDate.of(it.year, it.month, it.day) }.getOrNull() }
            ?: return null
        return when (cal.kind) {
            "date" -> date.atStartOfDay(zone).toInstant().toEpochMilli()
            "utc" -> {
                val t = cal.time ?: return null
                LocalDateTime.of(date, LocalTime.of(t.hour.coerceIn(0, 23), t.minute.coerceIn(0, 59)))
                    .toInstant(ZoneOffset.UTC).toEpochMilli()
            }
            else -> {
                val t = cal.time ?: return null
                date.atTime(LocalTime.of(t.hour.coerceIn(0, 23), t.minute.coerceIn(0, 59)))
                    .atZone(zone).toInstant().toEpochMilli()
            }
        }
    }

    /* ---- recurrence ---- */

    fun recurChoice(wire: String?): RecurChoice = when (wire?.uppercase()) {
        "DAILY" -> RecurChoice.DAILY
        "WEEKLY" -> RecurChoice.WEEKLY
        "MONTHLY" -> RecurChoice.MONTHLY
        "YEARLY" -> RecurChoice.YEARLY
        else -> RecurChoice.NONE
    }

    fun buildRule(freq: RecurChoice, interval: Int, byday: Set<String>): RecurrenceDto? {
        if (freq == RecurChoice.NONE) return null
        val n = interval.coerceIn(1, 99)
        val days = if (freq == RecurChoice.WEEKLY) {
            WEEKDAYS.filter { it in byday }.map { ByDayDto(weekday = it) }
        } else emptyList()
        return RecurrenceDto(
            freq = freq.wire ?: return null,
            interval = n,
            byday = days.takeIf { it.isNotEmpty() },
        )
    }

    fun toggleByday(byday: Set<String>, weekday: String): Set<String> =
        if (weekday in byday) byday - weekday else byday + weekday

    /* ---- alarms (VALARM relative triggers) ---- */

    /** Builds a negative RFC 5545 relative trigger; 0 → `PT0S` ("At time of event"). */
    fun triggerForMinutes(minutes: Int): String {
        val m = minutes.coerceAtLeast(0)
        if (m == 0) return "PT0S"
        val d = m / 1440
        val h = (m % 1440) / 60
        val mm = m % 60
        val sb = StringBuilder("-P")
        if (d > 0) sb.append(d).append('D')
        if (h > 0 || mm > 0) {
            sb.append('T')
            if (h > 0) sb.append(h).append('H')
            if (mm > 0) sb.append(mm).append('M')
        }
        return sb.toString()
    }

    /** Parses both `-PT15M` (web/editor) and `PT0S` / `-P1D`; null when malformed. */
    fun alarmMinutes(trigger: String?): Int? {
        if (trigger.isNullOrBlank()) return null
        val t = trigger.trim()
        val neg = t.startsWith("-")
        val body = if (neg) t.substring(1) else t
        val m = Regex("""^P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""")
            .matchEntire(body) ?: return null
        val weeks = m.groupValues[1].toIntOrNull() ?: 0
        val days = m.groupValues[2].toIntOrNull() ?: 0
        val hours = m.groupValues[3].toIntOrNull() ?: 0
        val mins = m.groupValues[4].toIntOrNull() ?: 0
        val secs = m.groupValues[5].toIntOrNull() ?: 0
        val total = (weeks * 7 + days) * 1440 + hours * 60 + mins + if (secs >= 30) 1 else 0
        return total
    }

    fun alarmLabelFor(minutes: Int): String =
        ALARM_PRESETS.firstOrNull { it.minutes == minutes }?.label
            ?: if (minutes <= 0) "At time of event" else "$minutes minutes before"

    fun alarmLabel(alarm: AlarmDto): String {
        val trigger = alarm.trigger ?: return "At time of event"
        val minutes = alarmMinutes(trigger) ?: return trigger
        return alarmLabelFor(minutes)
    }

    fun alarmsToDto(minutes: Set<Int>): List<AlarmDto> =
        minutes.filter { it >= 0 }.sorted().map { AlarmDto(action = "DISPLAY", trigger = triggerForMinutes(it)) }

    fun alarmsFromDto(alarms: List<AlarmDto>?): Set<Int> =
        alarms.orEmpty().filter { it.proximity.isNullOrBlank() }.map { alarmMinutes(it.trigger) ?: 0 }.toSet()

    fun arriveFromDto(alarms: List<AlarmDto>?): Boolean =
        alarms.orEmpty().any { it.proximity?.equals("ARRIVE", ignoreCase = true) == true }

    fun departFromDto(alarms: List<AlarmDto>?): Boolean =
        alarms.orEmpty().any { it.proximity?.equals("DEPART", ignoreCase = true) == true }

    /** Proximity alarms are only written when the event actually carries a geofence. */
    fun proximityAlarmsToDto(geo: GeoDto?, arrive: Boolean, depart: Boolean): List<AlarmDto> {
        if (geo == null) return emptyList()
        val out = mutableListOf<AlarmDto>()
        if (arrive) out += AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "ARRIVE")
        if (depart) out += AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "DEPART")
        return out
    }

    /* ---- attendees ---- */

    private val emailRegex = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

    fun parseAttendeeEmails(text: String): List<AttendeeDto> {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<AttendeeDto>()
        for (tok in text.split(Regex("""[\s,;]+"""))) {
            val raw = tok.trim()
            if (raw.isEmpty()) continue
            val email = raw.replace(Regex("""^mailto:""", RegexOption.IGNORE_CASE), "")
            if (!emailRegex.matches(email)) continue
            val lower = email.lowercase(Locale.US)
            if (!seen.add(lower)) continue
            out += AttendeeDto(
                uri = "mailto:$email",
                cn = null,
                role = "REQ-PARTICIPANT",
                partstat = "NEEDS-ACTION",
                rsvp = true,
            )
        }
        return out
    }

    fun attendeesToText(attendees: List<AttendeeDto>?): String =
        attendees.orEmpty().joinToString(", ") { it.uri.replace(Regex("""^mailto:""", RegexOption.IGNORE_CASE), "") }

    /* ---- draft initial state + validation + write payload ---- */

    fun initialDraft(
        target: EditorTarget,
        allCalendars: List<String>,
        today: LocalDate,
        zone: ZoneId,
    ): EditorDraft {
        target.restoredDraft?.let { return it }
        val item = target.item
        val kind = item?.kind ?: target.kind
        val cal = when {
            item == null -> null
            kind == "task" -> item.due ?: item.dtstart
            else -> item.dtstart
        }
        val local = toLocal(cal, zone)
        val allDay = cal?.kind == "date"
        // Tasks may have no due date at all (gap reminders); only events fall back to today.
        val date = local?.first
            ?: when {
                kind == "task" -> null
                target.date != null -> target.date
                else -> today
            }
        val defaultTime = when {
            target.startMinute != null -> LocalTime.of(
                (target.startMinute / 60).coerceIn(0, 23),
                (target.startMinute % 60).coerceIn(0, 59),
            )
            kind == "task" -> LocalTime.of(17, 0)
            else -> LocalTime.of(9, 0)
        }
        val time = local?.second?.withSecond(0)?.withNano(0) ?: defaultTime
        val duration = target.durationMinutes
            ?: if (item != null) itemDurationMinutes(item, zone) else 60
        val rule = item?.recurrence
        val freq = recurChoice(rule?.freq)
        val byday = if (freq == RecurChoice.WEEKLY) rule?.byday?.map { it.weekday }?.toSet().orEmpty() else emptySet()
        val calendarKey = target.calendarKey
            ?: item?.let { null }
            ?: allCalendars.firstOrNull()
        val occurrence = if (item != null && item.kind == "event" && item.recurrence != null) {
            target.occurrenceStart
        } else null
        return EditorDraft(
            kind = kind,
            calendarKey = calendarKey,
            title = item?.summary ?: target.prefilledTitle.orEmpty(),
            allDay = allDay,
            date = date,
            time = time,
            durationMinutes = duration,
            completed = item?.status == "COMPLETED",
            location = item?.location.orEmpty(),
            attendeesText = attendeesToText(item?.attendees),
            description = item?.description.orEmpty(),
            freq = freq,
            interval = (rule?.interval ?: 1).coerceIn(1, 99),
            byday = byday,
            alarms = alarmsFromDto(item?.alarms),
            scopeThis = false,
            occurrenceStart = occurrence,
            existingUid = item?.uid,
            geo = item?.geo,
            arrive = arriveFromDto(item?.alarms),
            depart = departFromDto(item?.alarms),
        )
    }

    fun validate(draft: EditorDraft): FieldErrors {
        val titleError = if (draft.title.trim().isEmpty()) {
            if (draft.isTask) Copy.TASK_TITLE_REQUIRED else Copy.EVENT_TITLE_REQUIRED
        } else null
        // A reminder with no due date is valid; an event must have a date.
        val dateError = if (draft.date == null && !draft.isTask) Copy.VALID_DATE_REQUIRED else null
        val geoError = if (!draft.isTask && (draft.arrive || draft.depart) && draft.geo == null) {
            "Add a geofence location for the arrive/depart reminder."
        } else null
        return FieldErrors(titleError, dateError, geoError)
    }

    /** Deep-link/cold-cache states and no-collection save block (design §4.7 / §9). */
    fun saveBlockedReason(draft: EditorDraft): String? {
        if (draft.calendarKey.isNullOrBlank()) return "Add a calendar collection first."
        if (draft.date == null && !draft.isTask) return Copy.VALID_DATE_REQUIRED
        return null
    }

    fun buildWriteFields(draft: EditorDraft, zone: ZoneId): WriteFields {
        val rule = buildRule(draft.freq, draft.interval, draft.byday)
        val clearRecurrence = rule == null && draft.isEdit
        if (draft.isTask) {
            return WriteFields(
                kind = "task",
                summary = draft.title.trim(),
                description = draft.description,
                location = draft.location.trim(),
                attendees = null,
                alarms = null,
                recurrence = rule,
                clearRecurrence = clearRecurrence,
                dtstart = null,
                due = calTimeFromInputs(draft.allDay, draft.date, draft.time, zone),
                clearDue = draft.date == null && draft.isEdit,
                duration = null,
                status = if (draft.completed) "COMPLETED" else "NEEDS-ACTION",
                percentComplete = if (draft.completed) 100 else 0,
                clearCompleted = !draft.completed && draft.isEdit,
                scope = null,
                occurrenceStart = null,
                geo = null,
                clearGeo = false,
            )
        }
        val useThis = draft.scopeThis && draft.canChooseScope
        return WriteFields(
            kind = "event",
            summary = draft.title.trim(),
            description = draft.description,
            location = draft.location.trim(),
            attendees = parseAttendeeEmails(draft.attendeesText),
            alarms = alarmsToDto(draft.alarms) + proximityAlarmsToDto(draft.geo, draft.arrive, draft.depart),
            recurrence = rule,
            clearRecurrence = clearRecurrence,
            dtstart = calTimeFromInputs(draft.allDay, draft.date, draft.time, zone),
            due = null,
            clearDue = false,
            duration = durationFromMinutes(draft.durationMinutes, draft.allDay),
            status = null,
            percentComplete = null,
            clearCompleted = false,
            scope = if (useThis) "this" else null,
            occurrenceStart = if (useThis) draft.occurrenceStart else null,
            geo = draft.geo,
            clearGeo = draft.geo == null && draft.isEdit,
        )
    }

    /* ---- session transitions (state after a failed write) ---- */

    fun startSave(session: EditorSession): Pair<EditorSession, FieldErrors> {
        val errors = validate(session.draft)
        val next = session.copy(
            saving = !errors.hasErrors,
            failure = null,
            titleError = errors.title,
            dateError = errors.date,
            geoError = errors.geo,
        )
        return next to errors
    }

    fun afterSaveFailure(session: EditorSession, message: String, offline: Boolean): EditorSession {
        val title = if (offline) Copy.SAVE_OFFLINE_TITLE else "Couldn't save — $message"
        return session.copy(
            saving = false,
            failure = WriteFailure(title = title, body = Copy.SAVE_KEPT_BODY, offline = offline),
        )
    }

    fun afterSaveSuccess(session: EditorSession): EditorSession =
        session.copy(saving = false, failure = null)

    fun afterDeleteFailure(session: EditorSession, message: String): EditorSession =
        session.copy(
            deleting = false,
            deleteError = "Couldn't delete — $message. The event is still in your calendar.",
        )

    fun draftChanged(session: EditorSession, draft: EditorDraft): EditorSession =
        session.copy(draft = draft, titleError = null, dateError = null, geoError = null)
}
