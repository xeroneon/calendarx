package dev.calendarx.app.data.api

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiDtosTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun healthEnvelope_parsesCalendarxServer() {
        val raw = """
            {"ok":true,"data":{"service":"server","name":"calendarx","version":"0.1.0","status":"ok"}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<HealthDataDto>>(raw)
        assertTrue(envelope.ok)
        assertNull(envelope.error)
        val data = envelope.data
        assertNotNull(data)
        assertEquals("calendarx", data?.name)
        assertEquals("0.1.0", data?.version)
        assertEquals("server", data?.service)
    }

    @Test
    fun loginEnvelope_parsesUserAndSessionToken() {
        val raw = """
            {"ok":true,"data":{"user":{"id":"u-1","email":"owner@example.com","createdAt":"2026-12-01T10:00:00.000Z"},"token":"session-abc123"}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<AuthSessionDto>>(raw)
        assertTrue(envelope.ok)
        val session = envelope.data
        assertNotNull(session)
        assertEquals("session-abc123", session?.token)
        assertEquals("u-1", session?.user?.id)
        assertEquals("owner@example.com", session?.user?.email)
        assertEquals("2026-12-01T10:00:00.000Z", session?.user?.createdAt)
    }

    @Test
    fun errorEnvelope_parsesCodeAndMessage() {
        val raw = """
            {"ok":false,"error":{"code":"bad_credentials","message":"invalid email or password"}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<HealthDataDto>>(raw)
        assertFalse(envelope.ok)
        assertNull(envelope.data)
        val error = envelope.error
        assertNotNull(error)
        assertEquals("bad_credentials", error?.code)
        assertEquals("invalid email or password", error?.message)
    }

    @Test
    fun loginRequest_serializesEmailAndPassword() {
        val encoded = json.encodeToString(LoginRequest("owner@example.com", "hunter2-secret"))
        assertEquals("""{"email":"owner@example.com","password":"hunter2-secret"}""", encoded)
    }

    @Test
    fun calendarList_parsesCollectionsWithOptionalColor() {
        val raw = """
            {"ok":true,"data":{"calendars":[
              {"key":"%2Fcalendars%2Fowner%2Fwork%2F","displayName":"Work","color":"#1A73E8"},
              {"key":"%2Fcalendars%2Fowner%2Fpersonal%2F","displayName":"Personal"}
            ]}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<CalendarListDto>>(raw)
        val calendars = envelope.data?.calendars.orEmpty()
        assertEquals(2, calendars.size)
        assertEquals("%2Fcalendars%2Fowner%2Fwork%2F", calendars[0].key)
        assertEquals("Work", calendars[0].displayName)
        assertEquals("#1A73E8", calendars[0].color)
        assertEquals("Personal", calendars[1].displayName)
        assertNull(calendars[1].color)
    }

    @Test
    fun occurrencesEnvelope_parsesTimedAndAllDayOccurrences() {
        val raw = """
            {"ok":true,"data":{"calendar":"/calendars/owner/work/","occurrences":[
              {"uid":"standup-1","startUtc":"2026-12-22T17:00:00Z","endUtc":"2026-12-22T17:30:00Z",
               "startLocal":"2026-12-22T9:0","allDay":false,
               "recurrenceId":{"kind":"utc","date":{"year":2026,"month":12,"day":22},
                               "time":{"hour":17,"minute":0,"second":0}},
               "fromRdate":false},
              {"uid":"holiday-1","startUtc":"2026-12-22T08:00:00Z","endUtc":"2026-12-23T08:00:00Z",
               "startLocal":"2026-12-22","allDay":true,
               "recurrenceId":{"kind":"date","date":{"year":2026,"month":12,"day":22}},
               "endLocal":"2026-12-22","unknownFutureField":true}
            ]}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<OccurrenceListDto>>(raw)
        val occurrences = envelope.data?.occurrences.orEmpty()
        assertEquals(2, occurrences.size)
        val timed = occurrences[0]
        assertEquals("standup-1", timed.uid)
        assertEquals("2026-12-22T17:00:00Z", timed.startUtc)
        assertEquals("2026-12-22T17:30:00Z", timed.endUtc)
        assertEquals("2026-12-22T9:0", timed.startLocal)
        assertFalse(timed.allDay)
        assertEquals("utc", timed.recurrenceId?.kind)
        assertEquals(2026, timed.recurrenceId?.date?.year)
        assertEquals(17, timed.recurrenceId?.time?.hour)
        assertEquals(false, timed.fromRdate)

        val allDay = occurrences[1]
        assertEquals("holiday-1", allDay.uid)
        assertTrue(allDay.allDay)
        assertEquals("2026-12-22", allDay.startLocal)
        assertEquals("date", allDay.recurrenceId?.kind)
        assertNull(allDay.recurrenceId?.time)
    }

    @Test
    fun itemListEnvelope_parsesSummaryForAgendaLookup() {
        // Shape emitted by GET /api/calendar/:key:
        // res.json({ ok: true, data: { calendar: toCollection(href, href), items: filtered } })
        // toCollection returns {key: encodeURIComponent(href), displayName: href, color?};
        // JSON.stringify drops undefined `color`/`description`, so none appear here.
        val raw = """
            {"ok":true,"data":{"calendar":{"key":"%2Fcalendars%2Fowner%2Fwork%2F","displayName":"/calendars/owner/work/"},"items":[
              {"uid":"standup-1","kind":"event","summary":"Daily standup","location":"Room 3",
               "dtstart":{"kind":"zoned","tzid":"America/Los_Angeles",
                          "date":{"year":2026,"month":12,"day":22},
                          "time":{"hour":9,"minute":0,"second":0}},
               "status":"CONFIRMED"},
              {"uid":"task-1","kind":"task","summary":"File taxes",
               "due":{"kind":"date","date":{"year":2026,"month":12,"day":23}}}
            ]}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<ItemListDto>>(raw)
        val data = envelope.data
        assertNotNull(data)
        assertEquals("%2Fcalendars%2Fowner%2Fwork%2F", data?.calendar?.key)
        assertEquals("/calendars/owner/work/", data?.calendar?.displayName)
        assertNull(data?.calendar?.color)
        val items = data?.items.orEmpty()
        assertEquals(2, items.size)
        assertEquals("Daily standup", items[0].summary)
        assertEquals("event", items[0].kind)
        assertEquals("America/Los_Angeles", items[0].dtstart?.tzid)
        assertEquals("CONFIRMED", items[0].status)
        assertEquals("task", items[1].kind)
        assertEquals(23, items[1].due?.date?.day)
    }
}
