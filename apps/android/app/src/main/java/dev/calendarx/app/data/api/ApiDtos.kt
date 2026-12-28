package dev.calendarx.app.data.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Wire DTOs for the CalendarX server JSON. The server (`apps/server`) is the contract:
 * every response is `{ok:true,data:...}` or `{ok:false,error:{code,message}}`.
 * Unknown keys are ignored (newer servers may add fields), and optional fields are nullable
 * because `JSON.stringify` drops `undefined` members.
 */
@Serializable
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: ApiErrorDto? = null,
)

@Serializable
data class ApiErrorDto(
    val code: String,
    val message: String,
)

/** `GET /api/health` → `data` (`{service,name,version,status}`). */
@Serializable
data class HealthDataDto(
    val name: String? = null,
    val version: String? = null,
    val service: String? = null,
    val status: String? = null,
)

/** `AuthUser` from `apps/server/src/auth.ts`. */
@Serializable
data class AuthUserDto(
    val id: String,
    val email: String,
    val createdAt: String? = null,
)

/** `POST /api/v1/auth/login|signup` → `data` (`{user,token}`). Token is a device token. */
@Serializable
data class AuthSessionDto(
    val user: AuthUserDto,
    val token: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    val label: String? = null,
)

@Serializable
data class SignupRequest(
    val email: String,
    val password: String,
    val label: String? = null,
)

@Serializable
data class LogoutDto(
    val signedOut: Boolean? = null,
)

@Serializable
data class MeTokenDto(
    val label: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class MeDto(
    val user: AuthUserDto,
    val token: MeTokenDto? = null,
)

/** `GET /api/v1/connections` — the signed-in account's connection (secrets stripped). */
@Serializable
data class ConnectionDto(
    val id: String,
    val name: String,
    val principalUrl: String,
    val auth: String? = null,
    val verified: Boolean? = null,
    val createdAt: String? = null,
)

@Serializable
data class ConnectionListDto(
    val connections: List<ConnectionDto>,
)

@Serializable
data class ConnectionTestRequest(
    val url: String,
    val auth: String? = null,
    val username: String? = null,
    val password: String? = null,
)

/** `POST /api/v1/connections/test` → `data` (`CalDavClient.probe()` result). */
@Serializable
data class ConnectionTestDto(
    val ok: Boolean = false,
    val principal: String? = null,
    val calendars: List<String>? = null,
)

@Serializable
data class SaveConnectionRequest(
    val name: String,
    val principalUrl: String,
    val auth: String,
    val username: String? = null,
    val password: String? = null,
)

@Serializable
data class SavedConnectionDto(
    val connection: ConnectionDto,
)

/** `CalendarCollection` from `packages/calendar/src/types.ts`. */
@Serializable
data class CalendarCollectionDto(
    val key: String,
    val displayName: String,
    val color: String? = null,
    val description: String? = null,
)

@Serializable
data class CalendarListDto(
    val calendars: List<CalendarCollectionDto>,
)

/** CalDAV `CalTime` union: `{kind:'date'|'utc'|'floating'|'zoned', date?, time?, tzid?}`. */
@Serializable
data class YmdDto(
    val year: Int,
    val month: Int,
    val day: Int,
)

@Serializable
data class HmsDto(
    val hour: Int,
    val minute: Int,
    // No default: kotlinx serializes with encodeDefaults=false, and omitting
    // second made the server write "DTSTART:…T2151undefinedZ" (Radicale 400/502).
    val second: Int,
)

@Serializable
data class CalTimeDto(
    val kind: String,
    val date: YmdDto? = null,
    val time: HmsDto? = null,
    val tzid: String? = null,
)

/**
 * `Occurrence` — server-expanded, no client RRULE engine. `startLocal` uses the server's
 * compact wall-clock form (`2026-12-22` for all-day, `2026-12-22T9:5` for timed; components are
 * not zero-padded). `startUtc`/`endUtc` are `YYYY-MM-DDTHH:MM:SSZ`.
 */
@Serializable
data class OccurrenceDto(
    val uid: String,
    val startUtc: String,
    val endUtc: String,
    val startLocal: String,
    val allDay: Boolean,
    val recurrenceId: CalTimeDto? = null,
    val fromRdate: Boolean? = null,
)

@Serializable
data class OccurrenceListDto(
    val calendar: String,
    val occurrences: List<OccurrenceDto>,
)

@Serializable
data class AttendeeDto(
    val uri: String,
    val cn: String? = null,
    val role: String? = null,
    val partstat: String? = null,
    val rsvp: Boolean? = null,
)

@Serializable
data class AlarmDto(
    val action: String? = null,
    val trigger: String? = null,
    val description: String? = null,
    /** RFC 9074 PROXIMITY: "ARRIVE" / "DEPART" for a geofenced alarm. */
    val proximity: String? = null,
)

/** `GeoLocation` from `packages/calendar/src/types.ts` (X-APPLE-STRUCTURED-LOCATION). */
@Serializable
data class GeoDto(
    val lat: Double,
    val lon: Double,
    val radius: Double? = null,
    val address: String? = null,
    val title: String? = null,
)

@Serializable
data class ByDayDto(
    val weekday: String,
    val ord: Int? = null,
)

@Serializable
data class RecurrenceDto(
    val freq: String,
    val interval: Int? = null,
    val count: Int? = null,
    val until: CalTimeDto? = null,
    val byday: List<ByDayDto>? = null,
)

/** `CalendarItem` (event or task) with the fields the read surfaces display. */
@Serializable
data class CalendarItemDto(
    val uid: String,
    val kind: String,
    val summary: String? = null,
    val description: String? = null,
    val location: String? = null,
    val geo: GeoDto? = null,
    val status: String? = null,
    val dtstart: CalTimeDto? = null,
    val dtend: CalTimeDto? = null,
    val due: CalTimeDto? = null,
    val duration: String? = null,
    val completed: CalTimeDto? = null,
    val percentComplete: Int? = null,
    val priority: Int? = null,
    val recurrence: RecurrenceDto? = null,
    val recurrenceId: CalTimeDto? = null,
    val attendees: List<AttendeeDto>? = null,
    val alarms: List<AlarmDto>? = null,
    val categories: List<String>? = null,
    val url: String? = null,
)

/** `GET /api/calendar/:key` → `data` (`{calendar: toCollection(href, href), items}`). */
@Serializable
data class ItemListDto(
    val calendar: CalendarCollectionDto,
    val items: List<CalendarItemDto>,
)

/** `PUT /api/v1/push/subscription` body (`routes/push.ts:30-53`). No defaults: the server
 *  requires an explicit `transport:"unifiedpush"` and rejects anything else. */
@Serializable
data class PushSubscriptionRequest(
    val transport: String,
    val endpoint: String,
)

/** `PushSubscription` persisted server-side (`routes/push.ts` + `push/registry.ts:20-27`). */
@Serializable
data class PushSubscriptionDto(
    val transport: String? = null,
    val endpoint: String? = null,
    val updatedAt: String? = null,
)

/** `GET/PUT /api/v1/push/subscription` → `{subscription: PushSubscription|null}`. */
@Serializable
data class PushSubscriptionDataDto(
    val subscription: PushSubscriptionDto? = null,
)

/** `DELETE /api/v1/push/subscription` → `{removed}`. */
@Serializable
data class PushRemovedDto(
    val removed: Boolean = false,
)

/**
 * Write-path wire shapes (XER-868). Read from the real route handlers in
 * `apps/server/src/routes/calendar-and-connections.ts`:
 *   POST   /api/v1/calendar/:key/items        201 {ok:true,data:{item,etag}}
 *   PATCH  /api/v1/calendar/:key/items/:uid   200 {ok:true,data:{item,etag}}
 *          (scope:"this" split adds {scope:"this",replacedOccurrence} and returns the detached item)
 *   DELETE /api/v1/calendar/:key/items/:uid   200 {ok:true,data:{deleted:uid}}
 *
 * Request body fields mirror `CalendarItem` in `packages/calendar/src/types.ts`.
 * `scope` and `occurrenceStart` are routing instructions the server strips before
 * merging with the existing item (XER-685); `recurrence`/`completed`/`due` ride as
 * JsonElement so an explicit JSON null can clear a field the server merges over.
 */
@Serializable
data class ItemWriteRequest(
    val kind: String? = null,
    val uid: String? = null,
    val summary: String? = null,
    val description: String? = null,
    val location: String? = null,
    val geo: JsonElement? = null,
    val dtstart: CalTimeDto? = null,
    val dtend: CalTimeDto? = null,
    val due: JsonElement? = null,
    val duration: String? = null,
    val status: String? = null,
    val percentComplete: Int? = null,
    val completed: JsonElement? = null,
    val recurrence: JsonElement? = null,
    val attendees: List<AttendeeDto>? = null,
    val alarms: List<AlarmDto>? = null,
    val categories: List<String>? = null,
    val url: String? = null,
    val priority: Int? = null,
    val scope: String? = null,
    val occurrenceStart: CalTimeDto? = null,
)

@Serializable
data class ItemMutationDto(
    val item: CalendarItemDto,
    val etag: String? = null,
    val scope: String? = null,
    val replacedOccurrence: CalTimeDto? = null,
)

@Serializable
data class DeleteItemDto(
    val deleted: String,
)
