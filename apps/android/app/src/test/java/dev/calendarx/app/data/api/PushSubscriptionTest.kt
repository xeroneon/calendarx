package dev.calendarx.app.data.api

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Subscription DTOs checked against the real `/api/v1/push/subscription` route
 * shapes (`apps/server/src/routes/push.ts` + `push/registry.ts`):
 *   GET    → {ok:true,data:{subscription: PushSubscription|null}}
 *   PUT    → 201 {ok:true,data:{subscription}}; body {transport:"unifiedpush",endpoint}
 *   DELETE → {ok:true,data:{removed}}
 */
class PushSubscriptionTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun getSubscriptionParsesNullFromRealRouteShape() {
        val parsed = json.decodeFromString<ApiEnvelope<PushSubscriptionDataDto>>(
            """{"ok":true,"data":{"subscription":null}}"""
        )
        assertTrue(parsed.ok)
        assertNull(parsed.data?.subscription)
    }

    @Test
    fun getAndPutSubscriptionParseTransportEndpointUpdatedAt() {
        val raw = """
            {"ok":true,"data":{"subscription":{
              "transport":"unifiedpush",
              "endpoint":"https://ntfy.example/calendarx-abc123",
              "updatedAt":"2026-12-22T10:00:00.000Z"
            }}}
        """.trimIndent()
        val parsed = json.decodeFromString<ApiEnvelope<PushSubscriptionDataDto>>(raw)
        assertTrue(parsed.ok)
        val sub = parsed.data?.subscription
        assertEquals("unifiedpush", sub?.transport)
        assertEquals("https://ntfy.example/calendarx-abc123", sub?.endpoint)
        assertEquals("2026-12-22T10:00:00.000Z", sub?.updatedAt)

        // Unknown future fields on the subscription are ignored.
        val withExtra = json.decodeFromString<ApiEnvelope<PushSubscriptionDataDto>>(
            """{"ok":true,"data":{"subscription":{"transport":"unifiedpush","endpoint":"https://ntfy.example/abc","extra":true}}}"""
        )
        assertEquals("https://ntfy.example/abc", withExtra.data?.subscription?.endpoint)
    }

    @Test
    fun putRequestEncodesUnifiedpushTransportAndEndpoint() {
        val body = ApiJson.encodeToString(PushSubscriptionRequest("unifiedpush", "https://ntfy.example/abc"))
        val obj = json.parseToJsonElement(body).jsonObject
        assertEquals(2, obj.size)
        assertEquals("unifiedpush", obj["transport"]?.jsonPrimitive?.content)
        assertEquals("https://ntfy.example/abc", obj["endpoint"]?.jsonPrimitive?.content)

        // The server requires explicit transport + endpoint; neither may be omitted.
        val named = json.parseToJsonElement(
            ApiJson.encodeToString(PushSubscriptionRequest(transport = "unifiedpush", endpoint = "https://ntfy.example/x"))
        ).jsonObject
        assertEquals(2, named.size)
        assertEquals("unifiedpush", named["transport"]?.jsonPrimitive?.content)
        assertEquals("https://ntfy.example/x", named["endpoint"]?.jsonPrimitive?.content)
    }

    @Test
    fun deleteSubscriptionParsesRemovedBoolean() {
        val removed = json.decodeFromString<ApiEnvelope<PushRemovedDto>>(
            """{"ok":true,"data":{"removed":true}}"""
        )
        assertTrue(removed.data?.removed == true)

        val notRemoved = json.decodeFromString<ApiEnvelope<PushRemovedDto>>(
            """{"ok":true,"data":{"removed":false}}"""
        )
        assertFalse(notRemoved.data?.removed == true)
    }

    @Test
    fun subscriptionErrorEnvelopeParsesAuthAndInvalidEndpoint() {
        val invalid = json.decodeFromString<ApiEnvelope<PushSubscriptionDataDto>>(
            """{"ok":false,"error":{"code":"invalid_endpoint","message":"endpoint must be an http(s) URL"}}"""
        )
        assertFalse(invalid.ok)
        assertNull(invalid.data)
        assertEquals("invalid_endpoint", invalid.error?.code)
        assertEquals("endpoint must be an http(s) URL", invalid.error?.message)

        val auth = json.decodeFromString<ApiEnvelope<PushSubscriptionDataDto>>(
            """{"ok":false,"error":{"code":"auth_required","message":"authentication required"}}"""
        )
        assertEquals("auth_required", auth.error?.code)
    }
}
