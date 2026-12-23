package dev.calendarx.app.data.api

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiV1DtosTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun loginRequestCarriesDeviceLabelAndOmitsItWhenAbsent() {
        val labelled = json.encodeToString(LoginRequest("owner@example.com", "pw", "Android · Pixel 9"))
        assertTrue(labelled.contains("\"label\":\"Android · Pixel 9\""))
        val bare = json.encodeToString(LoginRequest("owner@example.com", "pw"))
        assertFalse(bare.contains("label"))
    }

    @Test
    fun deviceLoginResponseParsesUserAndToken() {
        val raw = """{"ok":true,"data":{"user":{"id":"u1","email":"owner@example.com"},"token":"abc123"}}"""
        val parsed = json.decodeFromString<ApiEnvelope<AuthSessionDto>>(raw)
        assertTrue(parsed.ok)
        assertEquals("abc123", parsed.data?.token)
        assertEquals("owner@example.com", parsed.data?.user?.email)
    }

    @Test
    fun meResponseParsesTokenLabel() {
        val raw = """{"ok":true,"data":{"user":{"id":"u1","email":"owner@example.com"},"token":{"label":"Android · Pixel 9","createdAt":"2026-12-22T10:00:00.000Z"}}}"""
        val parsed = json.decodeFromString<ApiEnvelope<MeDto>>(raw)
        assertEquals("Android · Pixel 9", parsed.data?.token?.label)
        assertEquals("2026-12-22T10:00:00.000Z", parsed.data?.token?.createdAt)
    }

    @Test
    fun connectionsListAndProbeResultParse() {
        val list = json.decodeFromString<ApiEnvelope<ConnectionListDto>>(
            """{"ok":true,"data":{"connections":[{"id":"c1","name":"Home Calendar","principalUrl":"https://cloud.example/remote.php/dav","auth":"basic","verified":true,"createdAt":"2026-12-22T10:00:00.000Z"}]}}"""
        )
        val connection = list.data?.connections?.single()
        assertNotNull(connection)
        assertEquals("Home Calendar", connection?.name)
        assertEquals("https://cloud.example/remote.php/dav", connection?.principalUrl)
        assertEquals("basic", connection?.auth)

        val probe = json.decodeFromString<ApiEnvelope<ConnectionTestDto>>(
            """{"ok":true,"data":{"ok":true,"principal":"https://cloud.example/remote.php/dav/principals/me/","calendars":["Personal","Work"]}}"""
        )
        assertTrue(probe.data?.ok == true)
        assertEquals(listOf("Personal", "Work"), probe.data?.calendars)
    }

    @Test
    fun connectionRequestShapesMatchTheServer() {
        val testBody = json.encodeToString(ConnectionTestRequest("https://cloud.example/dav", "basic", "axel", "secret"))
        assertTrue(testBody.contains("\"url\""))
        assertTrue(testBody.contains("\"password\""))
        val saveBody = json.encodeToString(
            SaveConnectionRequest("Home Calendar", "https://cloud.example/dav", "app-password", "axel", "secret")
        )
        assertTrue(saveBody.contains("\"principalUrl\":\"https://cloud.example/dav\""))
    }

    @Test
    fun itemParsesAttendeesAlarmsRecurrenceAndTaskFields() {
        // Shape emitted by GET /api/calendar/:key (mounted at /api/v1):
        // res.json({ ok: true, data: { calendar: toCollection(href, href), items: filtered } })
        // JSON.stringify drops undefined `color`/`description`.
        val raw = """
            {"ok":true,"data":{"calendar":{"key":"%2Fcalendars%2Fowner%2Fwork%2F","displayName":"/calendars/owner/work/"},"items":[
              {"uid":"evt1","kind":"event","summary":"Design review","location":"Room 2",
               "description":"Bring notes","attendees":[{"uri":"mailto:alice@example.com","cn":"Alice"}],
               "alarms":[{"action":"DISPLAY","trigger":"-PT15M"}],
               "recurrence":{"freq":"WEEKLY","interval":1,"byday":[{"weekday":"TU"}]},
               "dtstart":{"kind":"zoned","tzid":"America/Los_Angeles","date":{"year":2026,"month":12,"day":22},"time":{"hour":9,"minute":0,"second":0}},
               "dtend":{"kind":"zoned","tzid":"America/Los_Angeles","date":{"year":2026,"month":12,"day":22},"time":{"hour":10,"minute":30,"second":0}}},
              {"uid":"t1","kind":"task","summary":"Send Q1 invoice","status":"IN_PROGRESS",
               "percentComplete":40,"due":{"kind":"date","date":{"year":2026,"month":12,"day":23}}}
            ]}}
        """.trimIndent()
        val parsed = json.decodeFromString<ApiEnvelope<ItemListDto>>(raw)
        val data = parsed.data
        assertNotNull(data)
        assertEquals("%2Fcalendars%2Fowner%2Fwork%2F", data?.calendar?.key)
        assertEquals("/calendars/owner/work/", data?.calendar?.displayName)
        assertNull(data?.calendar?.color)
        val items = data?.items.orEmpty()
        assertEquals(2, items.size)
        val event = items[0]
        assertEquals("Design review", event.summary)
        assertEquals("Alice", event.attendees?.single()?.cn)
        assertEquals("-PT15M", event.alarms?.single()?.trigger)
        assertEquals("WEEKLY", event.recurrence?.freq)
        assertEquals("TU", event.recurrence?.byday?.single()?.weekday)
        val task = items[1]
        assertEquals("task", task.kind)
        assertEquals("IN_PROGRESS", task.status)
        assertEquals(40, task.percentComplete)
        assertEquals(23, task.due?.date?.day)
    }

    @Test
    fun errorEnvelopeParsesAuthRequired() {
        val raw = """{"ok":false,"error":{"code":"auth_required","message":"authentication required"}}"""
        val parsed = json.decodeFromString<ApiEnvelope<HealthDataDto>>(raw)
        assertFalse(parsed.ok)
        assertEquals("auth_required", parsed.error?.code)
        assertEquals("authentication required", parsed.error?.message)
    }
}
