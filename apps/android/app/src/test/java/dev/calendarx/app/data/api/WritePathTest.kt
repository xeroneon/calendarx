package dev.calendarx.app.data.api

import dev.calendarx.app.domain.EditorRules
import dev.calendarx.app.domain.EditorDraft
import dev.calendarx.app.domain.RecurChoice
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Write-path wire tests built from the real server route shapes in
 * `apps/server/src/routes/calendar-and-connections.ts` (POST/PATCH/DELETE items)
 * and `packages/calendar/src/types.ts` (`CalendarItem`). No invented fixtures:
 * the response envelopes below match the handlers' `res.json`/`res.status(201)`
 * payloads field for field.
 */
class WritePathTest {

    private val la = ZoneId.of("America/Los_Angeles")

    @Test
    fun postItemResponseDecodesFromRealRouteShape() {
        val raw = """
            {
              "ok": true,
              "data": {
                "item": {
                  "uid": "evt_ab12cd",
                  "kind": "event",
                  "summary": "Design review",
                  "description": "Bring notes",
                  "location": "Room 2",
                  "dtstart": {"kind":"utc","date":{"year":2026,"month":12,"day":22},"time":{"hour":17,"minute":0,"second":0}},
                  "duration": "PT1H",
                  "attendees": [{"uri":"mailto:alice@example.com","cn":"Alice","role":"REQ-PARTICIPANT","partstat":"NEEDS-ACTION","rsvp":true}],
                  "alarms": [{"action":"DISPLAY","trigger":"-PT15M"}],
                  "recurrence": {"freq":"WEEKLY","interval":2,"byday":[{"weekday":"TU"},{"weekday":"TH"}]}
                },
                "etag": "\"3\""
              }
            }
        """.trimIndent()
        val parsed = ApiJson.decodeFromString(
            ApiEnvelope.serializer(ItemMutationDto.serializer()),
            raw,
        )
        assertTrue(parsed.ok)
        val data = parsed.data!!
        assertEquals("evt_ab12cd", data.item.uid)
        assertEquals("event", data.item.kind)
        assertEquals("Design review", data.item.summary)
        assertEquals("Bring notes", data.item.description)
        assertEquals("Room 2", data.item.location)
        assertEquals("PT1H", data.item.duration)
        assertEquals("utc", data.item.dtstart?.kind)
        assertEquals(17, data.item.dtstart?.time?.hour)
        assertEquals(1, data.item.attendees?.size)
        assertEquals("mailto:alice@example.com", data.item.attendees?.first()?.uri)
        assertEquals("-PT15M", data.item.alarms?.first()?.trigger)
        assertEquals("WEEKLY", data.item.recurrence?.freq)
        assertEquals(2, data.item.recurrence?.interval)
        assertEquals(listOf("TU", "TH"), data.item.recurrence?.byday?.map { it.weekday })
        assertEquals("\"3\"", data.etag)
        assertNull(data.scope)
        assertNull(data.replacedOccurrence)
    }

    @Test
    fun writeRequestCarriesGeofenceAndProximityAlarmsAndCanClearGeo() {
        val geo = GeoDto(lat = 38.3566, lon = -121.9877, radius = 150.0, title = "Target")
        val base = EditorDraft(
            kind = "event",
            calendarKey = "/c/main/",
            title = "Pickup",
            allDay = false,
            date = LocalDate.of(2026, 12, 22),
            time = LocalTime.of(9, 0),
            durationMinutes = 60,
            completed = false,
            location = "Target",
            attendeesText = "",
            description = "",
            freq = RecurChoice.NONE,
            interval = 1,
            byday = emptySet(),
            alarms = setOf(15),
            scopeThis = false,
            occurrenceStart = null,
            existingUid = null,
            geo = geo,
            arrive = true,
        )
        val created = EditorRules.buildWriteFields(base, la).toWriteRequest()
        val body = ApiJson.encodeToString(ItemWriteRequest.serializer(), created)
        assertTrue(body.contains("\"geo\""))
        assertTrue(body.contains("\"proximity\":\"ARRIVE\""))
        assertTrue(body.contains("-PT15M"))
        // encodeDefaults=false must not drop second=0 (server wrote ...T2151undefinedZ).
        assertTrue(body.contains("\"second\":0"))

        val cleared = EditorRules.buildWriteFields(base.copy(existingUid = "e1", geo = null, arrive = false), la).toWriteRequest()
        val clearedBody = ApiJson.encodeToString(ItemWriteRequest.serializer(), cleared)
        assertTrue(clearedBody.contains("\"geo\":null"))
        assertFalse(clearedBody.contains("proximity"))
    }

    @Test
    fun patchScopeThisResponseDecodesFromRealRouteShape() {
        val raw = """
            {
              "ok": true,
              "data": {
                "item": {
                  "uid": "evt_detached99",
                  "kind": "event",
                  "summary": "Design review — moved",
                  "dtstart": {"kind":"utc","date":{"year":2026,"month":12,"day":23},"time":{"hour":18,"minute":0,"second":0}},
                  "duration": "PT1H"
                },
                "etag": "\"7\"",
                "scope": "this",
                "replacedOccurrence": {"kind":"utc","date":{"year":2026,"month":12,"day":22},"time":{"hour":17,"minute":0,"second":0}}
              }
            }
        """.trimIndent()
        val parsed = ApiJson.decodeFromString(
            ApiEnvelope.serializer(ItemMutationDto.serializer()),
            raw,
        )
        val data = parsed.data!!
        assertEquals("evt_detached99", data.item.uid)
        assertEquals("this", data.scope)
        assertEquals("utc", data.replacedOccurrence?.kind)
        assertEquals(22, data.replacedOccurrence?.date?.day)
        assertEquals(17, data.replacedOccurrence?.time?.hour)
        assertEquals("\"7\"", data.etag)
    }

    @Test
    fun deleteItemResponseDecodesDeletedUid() {
        val parsed = ApiJson.decodeFromString(
            ApiEnvelope.serializer(DeleteItemDto.serializer()),
            """{"ok":true,"data":{"deleted":"evt_ab12cd"}}""",
        )
        assertEquals("evt_ab12cd", parsed.data?.deleted)
    }

    @Test
    fun errorEnvelopeDecodesCaldavFailure() {
        val parsed = ApiJson.decodeFromString(
            ApiEnvelope.serializer(ItemMutationDto.serializer()),
            """{"ok":false,"error":{"code":"caldav_error","message":"403 Forbidden"}}""",
        )
        assertFalse(parsed.ok)
        assertNull(parsed.data)
        assertEquals("caldav_error", parsed.error?.code)
        assertEquals("403 Forbidden", parsed.error?.message)
    }

    @Test
    fun createEventRequestEncodesRealCalendarItemFieldsInUtc() {
        val draft = eventDraft(
            title = "  Design review  ",
            location = " Room 2 ",
            attendees = "alice@example.com, BAD, ALICE@example.com; mailto:bob@example.com",
            freq = RecurChoice.WEEKLY,
            interval = 2,
            byday = setOf("TH", "TU"),
            alarms = setOf(15, 0),
            durationMinutes = 90,
        )
        val request = EditorRules.buildWriteFields(draft, la).toWriteRequest()
        val json = WriteJson.encodeToJsonElement(ItemWriteRequest.serializer(), request).jsonObject

        assertEquals("event", json["kind"]?.jsonPrimitive?.content)
        assertEquals("Design review", json["summary"]?.jsonPrimitive?.content)
        assertEquals("Bring notes", json["description"]?.jsonPrimitive?.content)
        assertEquals("Room 2", json["location"]?.jsonPrimitive?.content)
        assertEquals("PT90M", json["duration"]?.jsonPrimitive?.content)

        // 09:00 PST (Dec 22) is 17:00 UTC — the web XER-332 fix, mirrored in Kotlin.
        val dtstart = json["dtstart"]!!.jsonObject
        assertEquals("utc", dtstart["kind"]?.jsonPrimitive?.content)
        assertEquals(2026, dtstart["date"]!!.jsonObject["year"]?.jsonPrimitive?.int)
        assertEquals(12, dtstart["date"]!!.jsonObject["month"]?.jsonPrimitive?.int)
        assertEquals(22, dtstart["date"]!!.jsonObject["day"]?.jsonPrimitive?.int)
        assertEquals(17, dtstart["time"]!!.jsonObject["hour"]?.jsonPrimitive?.int)
        assertEquals(0, dtstart["time"]!!.jsonObject["minute"]?.jsonPrimitive?.int)

        val attendees = json["attendees"]!!.jsonArray
        assertEquals(2, attendees.size)
        assertEquals("mailto:alice@example.com", attendees[0].jsonObject["uri"]?.jsonPrimitive?.content)
        assertEquals("mailto:bob@example.com", attendees[1].jsonObject["uri"]?.jsonPrimitive?.content)
        assertEquals("REQ-PARTICIPANT", attendees[0].jsonObject["role"]?.jsonPrimitive?.content)
        assertTrue(attendees[0].jsonObject["rsvp"]!!.jsonPrimitive.boolean)

        val alarms = json["alarms"]!!.jsonArray
        assertEquals(2, alarms.size)
        assertEquals("DISPLAY", alarms[0].jsonObject["action"]?.jsonPrimitive?.content)
        assertEquals("PT0S", alarms[0].jsonObject["trigger"]?.jsonPrimitive?.content)
        assertEquals("-PT15M", alarms[1].jsonObject["trigger"]?.jsonPrimitive?.content)

        val recurrence = json["recurrence"]!!.jsonObject
        assertEquals("WEEKLY", recurrence["freq"]?.jsonPrimitive?.content)
        assertEquals(2, recurrence["interval"]?.jsonPrimitive?.int)
        val days = recurrence["byday"]!!.jsonArray.map { it.jsonObject["weekday"]!!.jsonPrimitive.content }
        assertEquals(listOf("TU", "TH"), days)

        // Server assigns uid on create; no scope/occurrenceStart for a non-recurring-scope save.
        assertFalse(json.containsKey("uid"))
        assertFalse(json.containsKey("scope"))
        assertFalse(json.containsKey("occurrenceStart"))
        assertFalse(json.containsKey("due"))
        assertFalse(json.containsKey("status"))
    }

    @Test
    fun allDayEventEncodesDateKindAndAllDayDuration() {
        val draft = eventDraft(allDay = true, time = LocalTime.of(9, 0), durationMinutes = 60)
        val json = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            EditorRules.buildWriteFields(draft, la).toWriteRequest(),
        ).jsonObject
        val dtstart = json["dtstart"]!!.jsonObject
        assertEquals("date", dtstart["kind"]?.jsonPrimitive?.content)
        assertFalse(dtstart.containsKey("time"))
        assertEquals(2026, dtstart["date"]!!.jsonObject["year"]!!.jsonPrimitive.int)
        assertEquals("P1D", json["duration"]?.jsonPrimitive?.content)
    }

    @Test
    fun recurringThisScopePatchCarriesScopeAndOccurrenceStart() {
        val occurrence = CalTimeDto(
            kind = "utc",
            date = YmdDto(2026, 12, 22),
            time = HmsDto(17, 0, 0),
        )
        val draft = eventDraft(
            freq = RecurChoice.WEEKLY,
            byday = setOf("TU"),
            existingUid = "evt_master",
            scopeThis = true,
            occurrenceStart = occurrence,
        )
        val fields = EditorRules.buildWriteFields(draft, la)
        assertEquals("this", fields.scope)
        assertEquals(occurrence, fields.occurrenceStart)
        val json = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            fields.toWriteRequest(),
        ).jsonObject
        assertEquals("this", json["scope"]?.jsonPrimitive?.content)
        val occ = json["occurrenceStart"]!!.jsonObject
        assertEquals("utc", occ["kind"]?.jsonPrimitive?.content)
        assertEquals(22, occ["date"]!!.jsonObject["day"]!!.jsonPrimitive.int)
        assertEquals(17, occ["time"]!!.jsonObject["hour"]!!.jsonPrimitive.int)
        // PATCH still sends the edited fields the split copies into the detached item.
        assertEquals("WEEKLY", json["recurrence"]!!.jsonObject["freq"]?.jsonPrimitive?.content)
    }

    @Test
    fun seriesEditOmitsScopeSoTheWholeSeriesIsPatched() {
        val occurrence = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0))
        val draft = eventDraft(
            freq = RecurChoice.WEEKLY,
            existingUid = "evt_master",
            scopeThis = false,
            occurrenceStart = occurrence,
        )
        val fields = EditorRules.buildWriteFields(draft, la)
        assertNull(fields.scope)
        assertNull(fields.occurrenceStart)
        val json = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            fields.toWriteRequest(),
        ).jsonObject
        assertFalse(json.containsKey("scope"))
        assertFalse(json.containsKey("occurrenceStart"))
    }

    @Test
    fun clearingRecurrenceAndCompletionSendsExplicitJsonNull() {
        val noRecurrence = eventDraft(
            freq = RecurChoice.NONE,
            existingUid = "evt_master",
        )
        val eventJson = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            EditorRules.buildWriteFields(noRecurrence, la).toWriteRequest(),
        ).jsonObject
        assertTrue(eventJson.containsKey("recurrence"))
        assertEquals(JsonNull, eventJson["recurrence"])

        val task = EditorDraft(
            kind = "task",
            calendarKey = "/c/",
            title = "Send invoice",
            allDay = false,
            date = LocalDate.of(2026, 12, 22),
            time = LocalTime.of(17, 0),
            durationMinutes = 60,
            completed = false,
            location = "",
            attendeesText = "",
            description = "Uncompleted in the editor",
            freq = RecurChoice.NONE,
            interval = 1,
            byday = emptySet(),
            alarms = emptySet(),
            scopeThis = false,
            occurrenceStart = null,
            existingUid = "tdo_1",
        )
        val taskJson = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            EditorRules.buildWriteFields(task, la).toWriteRequest(),
        ).jsonObject
        assertEquals("task", taskJson["kind"]?.jsonPrimitive?.content)
        assertEquals("NEEDS-ACTION", taskJson["status"]?.jsonPrimitive?.content)
        assertEquals(0, taskJson["percentComplete"]?.jsonPrimitive?.int)
        assertTrue(taskJson.containsKey("completed"))
        assertEquals(JsonNull, taskJson["completed"])
        assertEquals("utc", taskJson["due"]!!.jsonObject["kind"]?.jsonPrimitive?.content)
        assertFalse(taskJson.containsKey("attendees"))
        assertFalse(taskJson.containsKey("alarms"))
        assertEquals(JsonNull, taskJson["recurrence"])
    }

    @Test
    fun taskCompletionPatchMatchesWebShape() {
        val complete = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            taskCompletionRequest(true),
        ).jsonObject
        assertEquals("COMPLETED", complete["status"]?.jsonPrimitive?.content)
        assertEquals(100, complete["percentComplete"]?.jsonPrimitive?.int)
        assertFalse(complete.containsKey("completed"))

        val uncomplete = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            taskCompletionRequest(false),
        ).jsonObject
        assertEquals("NEEDS-ACTION", uncomplete["status"]?.jsonPrimitive?.content)
        assertEquals(0, uncomplete["percentComplete"]?.jsonPrimitive?.int)
        assertTrue(uncomplete.containsKey("completed"))
        assertEquals(JsonNull, uncomplete["completed"])
        assertEquals(3, uncomplete.keys.size)
    }

    @Test
    fun clearingDueSendsExplicitJsonNullAndNewUndatedTaskOmitsDue() {
        val undatedEdit = EditorDraft(
            kind = "task",
            calendarKey = "/c/",
            title = "Clean espresso machine",
            allDay = false,
            date = null,
            time = LocalTime.of(17, 0),
            durationMinutes = 60,
            completed = false,
            location = "",
            attendeesText = "",
            description = "Repeating chore",
            freq = RecurChoice.NONE,
            interval = 1,
            byday = emptySet(),
            alarms = emptySet(),
            scopeThis = false,
            occurrenceStart = null,
            existingUid = "chore-espresso",
        )
        val cleared = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            EditorRules.buildWriteFields(undatedEdit, la).toWriteRequest(),
        ).jsonObject
        assertTrue(cleared.containsKey("due"))
        assertEquals(JsonNull, cleared["due"])

        val created = WriteJson.encodeToJsonElement(
            ItemWriteRequest.serializer(),
            EditorRules.buildWriteFields(undatedEdit.copy(existingUid = null), la).toWriteRequest(),
        ).jsonObject
        assertFalse(created.containsKey("due"))
    }

    private fun eventDraft(
        title: String = "Design review",
        allDay: Boolean = false,
        time: LocalTime = LocalTime.of(9, 0),
        durationMinutes: Int = 60,
        location: String = "",
        attendees: String = "",
        freq: RecurChoice = RecurChoice.NONE,
        interval: Int = 1,
        byday: Set<String> = emptySet(),
        alarms: Set<Int> = emptySet(),
        existingUid: String? = null,
        scopeThis: Boolean = false,
        occurrenceStart: CalTimeDto? = null,
    ): EditorDraft = EditorDraft(
        kind = "event",
        calendarKey = "/calendars/u/demo/",
        title = title,
        allDay = allDay,
        date = LocalDate.of(2026, 12, 22),
        time = time,
        durationMinutes = durationMinutes,
        completed = false,
        location = location,
        attendeesText = attendees,
        description = "Bring notes",
        freq = freq,
        interval = interval,
        byday = byday,
        alarms = alarms,
        scopeThis = scopeThis,
        occurrenceStart = occurrenceStart,
        existingUid = existingUid,
    )
}
