package dev.calendarx.app.domain

import dev.calendarx.app.data.api.AlarmDto
import dev.calendarx.app.data.api.AttendeeDto
import dev.calendarx.app.data.api.ApiResult
import dev.calendarx.app.data.api.ByDayDto
import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.GeoDto
import dev.calendarx.app.data.api.HmsDto
import dev.calendarx.app.data.api.RecurrenceDto
import dev.calendarx.app.data.api.YmdDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class EditorRulesTest {

    private val la = ZoneId.of("America/Los_Angeles")

    @Test
    fun timedCalTimeConvertsLocalWallClockThroughDstToUtc() {
        val winter = EditorRules.calTimeFromInputs(
            allDay = false,
            date = LocalDate.of(2026, 12, 22),
            time = LocalTime.of(9, 0),
            zone = la,
        )!!
        assertEquals("utc", winter.kind)
        assertEquals(YmdDto(2026, 12, 22), winter.date)
        assertEquals(HmsDto(17, 0, 0), winter.time)

        // 2026-03-08 is US spring-forward day: 09:00 PDT is 16:00 UTC (not 17:00).
        val summer = EditorRules.calTimeFromInputs(
            allDay = false,
            date = LocalDate.of(2026, 3, 8),
            time = LocalTime.of(9, 0),
            zone = la,
        )!!
        assertEquals(YmdDto(2026, 3, 8), summer.date)
        assertEquals(HmsDto(16, 0, 0), summer.time)
    }

    @Test
    fun allDayCalTimeIsRfcDateWithoutTime() {
        val cal = EditorRules.calTimeFromInputs(true, LocalDate.of(2026, 12, 22), LocalTime.of(9, 0), la)!!
        assertEquals("date", cal.kind)
        assertEquals(YmdDto(2026, 12, 22), cal.date)
        assertNull(cal.time)
        assertNull(EditorRules.calTimeFromInputs(false, null, LocalTime.of(9, 0), la))
    }

    @Test
    fun toLocalReadsUtcBackIntoDeviceZone() {
        val utc = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0))
        val (date, time) = EditorRules.toLocal(utc, la)!!
        assertEquals(LocalDate.of(2026, 12, 22), date)
        assertEquals(LocalTime.of(9, 0), time)

        val allDay = CalTimeDto("date", YmdDto(2026, 12, 22), null)
        val (d2, t2) = EditorRules.toLocal(allDay, la)!!
        assertEquals(LocalDate.of(2026, 12, 22), d2)
        assertNull(t2)
    }

    @Test
    fun durationMathMatchesWebSpanModel() {
        assertEquals("10:30", EditorRules.endTimeLabel(LocalTime.of(9, 0), 90))
        assertEquals("00:30", EditorRules.endTimeLabel(LocalTime.of(23, 30), 60))
        assertEquals("1 hour · ends 10:00", EditorRules.durationSummary(LocalTime.of(9, 0), 60, false))
        assertEquals("1.5 hours · ends 10:30", EditorRules.durationSummary(LocalTime.of(9, 0), 90, false))
        assertEquals("All day", EditorRules.durationSummary(LocalTime.of(9, 0), 60, true))
        assertEquals("PT90M", EditorRules.durationFromMinutes(90, false))
        assertEquals("P1D", EditorRules.durationFromMinutes(60, true))
        assertEquals("P2D", EditorRules.durationFromMinutes(2880, true))
        assertEquals(90, EditorRules.parseDurationMinutes("PT1H30M"))
        assertEquals(1440, EditorRules.parseDurationMinutes("P1D"))
        assertNull(EditorRules.parseDurationMinutes("nonsense"))
    }

    @Test
    fun itemDurationFallsBackToDtendAndDefaultsToHour() {
        val item = CalendarItemDto(
            uid = "e1",
            kind = "event",
            dtstart = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0)),
            dtend = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(18, 30, 0)),
        )
        assertEquals(90, EditorRules.itemDurationMinutes(item, la))
        assertEquals(60, EditorRules.itemDurationMinutes(null, la))
        assertEquals(45, EditorRules.itemDurationMinutes(item.copy(duration = "PT45M"), la))
    }

    @Test
    fun validationRequiresTitleAndDateWithExactCopy() {
        val base = draft()
        val noTitle = EditorRules.validate(base.copy(title = "   "))
        assertEquals(Copy.EVENT_TITLE_REQUIRED, noTitle.title)
        assertNull(noTitle.date)
        val taskNoTitle = EditorRules.validate(base.copy(kind = "task", title = ""))
        assertEquals(Copy.TASK_TITLE_REQUIRED, taskNoTitle.title)
        val noDate = EditorRules.validate(base.copy(date = null))
        assertNull(noDate.title)
        assertEquals(Copy.VALID_DATE_REQUIRED, noDate.date)
        assertFalse(EditorRules.validate(base).hasErrors)
    }

    @Test
    fun saveBlockedWithoutCollectionOrDate() {
        assertEquals("Add a calendar collection first.", EditorRules.saveBlockedReason(draft().copy(calendarKey = null)))
        assertEquals(Copy.VALID_DATE_REQUIRED, EditorRules.saveBlockedReason(draft().copy(date = null)))
        assertNull(EditorRules.saveBlockedReason(draft()))
    }

    @Test
    fun alarmTriggersRoundTripIncludingAtTimeOfEvent() {
        assertEquals("PT0S", EditorRules.triggerForMinutes(0))
        assertEquals("-PT15M", EditorRules.triggerForMinutes(15))
        assertEquals("-PT1H", EditorRules.triggerForMinutes(60))
        assertEquals("-PT1H30M", EditorRules.triggerForMinutes(90))
        assertEquals("-P1D", EditorRules.triggerForMinutes(1440))
        assertEquals(0, EditorRules.alarmMinutes("PT0S"))
        assertEquals(15, EditorRules.alarmMinutes("-PT15M"))
        assertEquals(60, EditorRules.alarmMinutes("PT1H"))
        assertEquals(1440, EditorRules.alarmMinutes("-P1D"))
        assertNull(EditorRules.alarmMinutes("not-a-duration"))

        val dto = EditorRules.alarmsToDto(setOf(15, 0, 1440))
        assertEquals(
            listOf("PT0S", "-PT15M", "-P1D"),
            dto.map { it.trigger },
        )
        assertTrue(dto.all { it.action == "DISPLAY" })
        assertEquals(setOf(0, 15, 1440), EditorRules.alarmsFromDto(dto))
        assertEquals("At time of event", EditorRules.alarmLabel(AlarmDto(trigger = "PT0S")))
        assertEquals("15 minutes before", EditorRules.alarmLabel(AlarmDto(trigger = "-PT15M")))
        assertEquals("1 day before", EditorRules.alarmLabel(AlarmDto(trigger = "-P1D")))
    }

    @Test
    fun attendeesParseDedupesAndFiltersInvalidTokens() {
        val parsed = EditorRules.parseAttendeeEmails(
            "alice@example.com, BAD, ALICE@example.com; mailto:bob@example.com  carol@example.org",
        )
        assertEquals(
            listOf("mailto:alice@example.com", "mailto:bob@example.com", "mailto:carol@example.org"),
            parsed.map { it.uri },
        )
        assertEquals("alice@example.com, bob@example.com", EditorRules.attendeesToText(parsed.take(2)))
        assertTrue(EditorRules.parseAttendeeEmails("  ,, ; ").isEmpty())
        assertEquals("REQ-PARTICIPANT", parsed.first().role)
        assertEquals("NEEDS-ACTION", parsed.first().partstat)
        assertEquals(true, parsed.first().rsvp)
    }

    @Test
    fun recurrenceRuleBuilderMirrorsWebBuildRule() {
        assertNull(EditorRules.buildRule(RecurChoice.NONE, 3, setOf("MO")))
        val weekly = EditorRules.buildRule(RecurChoice.WEEKLY, 2, setOf("FR", "MO", "WE"))!!
        assertEquals("WEEKLY", weekly.freq)
        assertEquals(2, weekly.interval)
        assertEquals(listOf("MO", "WE", "FR"), weekly.byday?.map { it.weekday })
        val daily = EditorRules.buildRule(RecurChoice.DAILY, 0, setOf("MO"))!!
        assertEquals("DAILY", daily.freq)
        assertEquals(1, daily.interval)
        assertNull(daily.byday)
        val capped = EditorRules.buildRule(RecurChoice.MONTHLY, 500, emptySet())!!
        assertEquals(99, capped.interval)
        assertEquals(setOf("MO", "TU"), EditorRules.toggleByday(setOf("MO"), "TU"))
        assertEquals(setOf("TU"), EditorRules.toggleByday(setOf("MO", "TU"), "MO"))
    }

    @Test
    fun initialDraftFromRecurringEventOffersThisOccurrenceScope() {
        val occurrence = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0))
        val item = CalendarItemDto(
            uid = "evt_master",
            kind = "event",
            summary = "Design review",
            description = "Bring notes",
            location = "Room 2",
            dtstart = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0)),
            duration = "PT1H",
            recurrence = RecurrenceDto(
                freq = "WEEKLY",
                interval = 2,
                byday = listOf(ByDayDto("TU"), ByDayDto("TH")),
            ),
            attendees = listOf(AttendeeDto("mailto:alice@example.com")),
            alarms = listOf(AlarmDto("DISPLAY", "-PT15M")),
        )
        val draft = EditorRules.initialDraft(
            target = EditorTarget(
                kind = "event",
                calendarKey = "/c/work/",
                item = item,
                occurrenceStart = occurrence,
            ),
            allCalendars = listOf("/c/work/", "/c/home/"),
            today = LocalDate.of(2026, 12, 1),
            zone = la,
        )
        assertEquals("Design review", draft.title)
        assertEquals("/c/work/", draft.calendarKey)
        assertEquals(LocalDate.of(2026, 12, 22), draft.date)
        assertEquals(LocalTime.of(9, 0), draft.time)
        assertEquals(60, draft.durationMinutes)
        assertEquals(RecurChoice.WEEKLY, draft.freq)
        assertEquals(2, draft.interval)
        assertEquals(setOf("TU", "TH"), draft.byday)
        assertEquals(setOf(15), draft.alarms)
        assertEquals("alice@example.com", draft.attendeesText)
        assertEquals("Room 2", draft.location)
        assertEquals("Bring notes", draft.description)
        assertEquals("evt_master", draft.existingUid)
        assertFalse(draft.scopeThis)
        assertTrue(draft.canChooseScope)
        assertEquals(occurrence, draft.occurrenceStart)
    }

    @Test
    fun initialDraftForNewTappedSlotAndTaskDefaults() {
        val tapped = EditorRules.initialDraft(
            target = EditorTarget(
                kind = "event",
                calendarKey = null,
                date = LocalDate.of(2026, 12, 22),
                startMinute = 14 * 60,
                durationMinutes = 30,
            ),
            allCalendars = listOf("/c/work/"),
            today = LocalDate.of(2026, 12, 1),
            zone = la,
        )
        assertEquals("/c/work/", tapped.calendarKey)
        assertEquals(LocalDate.of(2026, 12, 22), tapped.date)
        assertEquals(LocalTime.of(14, 0), tapped.time)
        assertEquals(30, tapped.durationMinutes)
        assertEquals(RecurChoice.NONE, tapped.freq)
        assertNull(tapped.existingUid)

        val task = EditorRules.initialDraft(
            target = EditorTarget(kind = "task", date = LocalDate.of(2026, 12, 22), prefilledTitle = "Pay rent"),
            allCalendars = emptyList(),
            today = LocalDate.of(2026, 12, 1),
            zone = la,
        )
        assertEquals("task", task.kind)
        assertEquals("Pay rent", task.title)
        assertEquals(LocalTime.of(17, 0), task.time)
        // A reminder with no stored due date stays undated — the editor must not add today.
        assertNull(task.date)
        assertNull(task.calendarKey)
        assertFalse(task.canChooseScope)
    }

    @Test
    fun taskMayHaveNoDueDateAndClearsAStoredDueOnEdit() {
        val undated = draft().copy(
            kind = "task",
            date = null,
            existingUid = "tdo_1",
        )
        assertFalse(EditorRules.validate(undated).hasErrors)
        assertNull(EditorRules.saveBlockedReason(undated))
        val fields = EditorRules.buildWriteFields(undated, la)
        assertNull(fields.due)
        assertTrue(fields.clearDue)

        val newUndated = EditorRules.buildWriteFields(
            draft().copy(kind = "task", date = null, existingUid = null),
            la,
        )
        assertNull(newUndated.due)
        assertFalse(newUndated.clearDue)

        val dated = EditorRules.buildWriteFields(
            draft().copy(kind = "task", existingUid = "tdo_1"),
            la,
        )
        assertEquals("utc", dated.due?.kind)
        assertFalse(dated.clearDue)
    }

    @Test
    fun taskWriteFieldsCarryCompletionAndNoAttendeesOrAlarms() {
        val fields = EditorRules.buildWriteFields(
            draft().copy(kind = "task", completed = true, attendeesText = "a@b.co", alarms = setOf(15)),
            la,
        )
        assertEquals("task", fields.kind)
        assertEquals("COMPLETED", fields.status)
        assertEquals(100, fields.percentComplete)
        assertFalse(fields.clearCompleted)
        assertNull(fields.attendees)
        assertNull(fields.alarms)
        assertEquals("utc", fields.due?.kind)
        assertNull(fields.dtstart)
        assertNull(fields.scope)
    }

    @Test
    fun scopeThisOnlyAppliesWhenOccurrenceIsKnownAndEventRecurs() {
        val occurrence = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0))
        val recurring = draft().copy(
            freq = RecurChoice.WEEKLY,
            existingUid = "evt_master",
            occurrenceStart = occurrence,
            scopeThis = true,
        )
        val thisFields = EditorRules.buildWriteFields(recurring, la)
        assertEquals("this", thisFields.scope)
        assertEquals(occurrence, thisFields.occurrenceStart)

        val noOccurrence = recurring.copy(occurrenceStart = null)
        assertFalse(noOccurrence.canChooseScope)
        assertNull(EditorRules.buildWriteFields(noOccurrence, la).scope)
    }

    @Test
    fun failedSaveKeepsDraftIntactAndShowsOfflineOrServerBanner() {
        val initial = draft()
        val session0 = EditorSession(draft = initial, initialDraft = initial)
        val (saving, errors) = EditorRules.startSave(session0)
        assertFalse(errors.hasErrors)
        assertTrue(saving.saving)

        val offline = EditorRules.afterSaveFailure(saving, "Could not reach the server", offline = true)
        assertFalse(offline.saving)
        assertEquals(Copy.SAVE_OFFLINE_TITLE, offline.failure?.title)
        assertEquals(Copy.SAVE_KEPT_BODY, offline.failure?.body)
        assertTrue(offline.failure!!.offline)
        assertEquals(initial, offline.draft)
        assertFalse(offline.dirty)

        val server = EditorRules.afterSaveFailure(saving, "caldav_error: 502 bad gateway", offline = false)
        assertEquals("Couldn't save — caldav_error: 502 bad gateway", server.failure?.title)
        assertEquals(Copy.SAVE_KEPT_BODY, server.failure?.body)
        assertFalse(server.failure!!.offline)
        assertEquals(initial, server.draft)

        val edited = EditorRules.draftChanged(saving, initial.copy(title = "Changed"))
        assertEquals("Changed", edited.draft.title)
        assertEquals(edited.draft, EditorRules.afterSaveFailure(edited, "boom", false).draft)
        assertNull(EditorRules.afterSaveSuccess(saving).failure)
        assertFalse(EditorRules.afterSaveSuccess(saving).saving)
    }

    @Test
    fun validationFailureDoesNotEnterSavingOrTouchDraft() {
        val empty = draft().copy(title = "")
        val session = EditorSession(draft = empty, initialDraft = empty)
        val (next, errors) = EditorRules.startSave(session)
        assertFalse(next.saving)
        assertEquals(Copy.EVENT_TITLE_REQUIRED, errors.title)
        assertEquals(Copy.EVENT_TITLE_REQUIRED, next.titleError)
        assertEquals(empty, next.draft)
        val fixed = EditorRules.draftChanged(next, empty.copy(title = "Fixed"))
        assertNull(fixed.titleError)
    }

    @Test
    fun deleteFailureKeepsEditorStateAndUsesExactStripCopy() {
        val initial = draft()
        val session = EditorSession(draft = initial, initialDraft = initial, deleting = true, deleteTarget = true)
        val failed = EditorRules.afterDeleteFailure(session, "502 bad gateway")
        assertFalse(failed.deleting)
        assertEquals(
            "Couldn't delete — 502 bad gateway. The event is still in your calendar.",
            failed.deleteError,
        )
        assertEquals(initial, failed.draft)
    }

    @Test
    fun writeOutcomeMaps401NetworkAndCaldavErrors() {
        assertEquals(WriteOutcome.Success, ApiResult.Ok(Unit).toWriteOutcome())
        assertEquals(
            WriteOutcome.AuthExpired,
            ApiResult.Err("authentication required", code = "auth_required", httpStatus = 401).toWriteOutcome(),
        )
        assertEquals(
            WriteOutcome.AuthExpired,
            ApiResult.Err("expired", httpStatus = 401).toWriteOutcome(),
        )
        assertEquals(
            WriteOutcome.Failed("Could not reach the server", offline = true),
            ApiResult.Err("Could not reach the server", code = "network").toWriteOutcome(),
        )
        assertEquals(
            WriteOutcome.Failed("CalDAV 502", offline = false),
            ApiResult.Err("CalDAV 502", code = "caldav_error", httpStatus = 502).toWriteOutcome(),
        )
    }

    @Test
    fun alarmLabelHandlesExistingPositiveAndNegativeTriggers() {
        assertEquals("15 minutes before", EditorRules.alarmLabel(AlarmDto(trigger = "-PT15M")))
        assertEquals("15 minutes before", EditorRules.alarmLabel(AlarmDto(trigger = "PT15M")))
        assertEquals("At time of event", EditorRules.alarmLabel(AlarmDto(trigger = null)))
        assertNotNull(EditorRules.alarmMinutes("PT0S"))
        assertTrue(EditorRules.alarmsToDto(emptySet()).isEmpty())
    }

    @Test
    fun geofenceAndProximityAlarmsRoundTripThroughTheEditor() {
        val geo = GeoDto(lat = 38.3566, lon = -121.9877, radius = 150.0, address = "300 Nut Tree Pkwy", title = "Target")
        val item = CalendarItemDto(
            uid = "e-geo",
            kind = "event",
            summary = "Pickup order",
            dtstart = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0)),
            geo = geo,
            alarms = listOf(
                AlarmDto(action = "DISPLAY", trigger = "PT0S", proximity = "ARRIVE"),
                AlarmDto(action = "DISPLAY", trigger = "-PT15M"),
            ),
        )
        // Proximity alarms are not time presets; only the timed alarm shows in the sheet.
        assertEquals(setOf(15), EditorRules.alarmsFromDto(item.alarms))
        assertTrue(EditorRules.arriveFromDto(item.alarms))
        assertFalse(EditorRules.departFromDto(item.alarms))

        val draft = EditorRules.initialDraft(
            EditorTarget(kind = "event", calendarKey = "/c/main/", item = item),
            listOf("/c/main/"),
            LocalDate.of(2026, 12, 22),
            la,
        )
        assertEquals(geo, draft.geo)
        assertTrue(draft.arrive)
        assertFalse(draft.depart)

        val fields = EditorRules.buildWriteFields(draft, la)
        assertEquals(geo, fields.geo)
        assertFalse(fields.clearGeo)
        val alarms = fields.alarms.orEmpty()
        assertTrue(alarms.any { it.proximity == "ARRIVE" && it.trigger == "PT0S" })
        assertTrue(alarms.any { it.proximity == null && it.trigger == "-PT15M" })
    }

    @Test
    fun clearingAGeofenceSendsNullAndProximityWithoutAGeoIsRejected() {
        val draft = draft().copy(existingUid = "e1")
        val fields = EditorRules.buildWriteFields(draft, la)
        assertNull(fields.geo)
        assertTrue(fields.clearGeo)

        val bad = draft().copy(arrive = true, geo = null)
        val errors = EditorRules.validate(bad)
        assertNotNull(errors.geo)
        assertTrue(errors.hasErrors)
    }

    private fun draft(): EditorDraft = EditorDraft(
        kind = "event",
        calendarKey = "/c/work/",
        title = "Design review",
        allDay = false,
        date = LocalDate.of(2026, 12, 22),
        time = LocalTime.of(9, 0),
        durationMinutes = 60,
        completed = false,
        location = "",
        attendeesText = "",
        description = "",
        freq = RecurChoice.NONE,
        interval = 1,
        byday = emptySet(),
        alarms = emptySet(),
        scopeThis = false,
        occurrenceStart = null,
        existingUid = null,
    )
}
