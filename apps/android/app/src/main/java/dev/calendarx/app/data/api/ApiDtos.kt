package dev.calendarx.app.data.api

import kotlinx.serialization.Serializable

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

/** `POST /api/auth/login` → `data` (`{user,token}`). */
@Serializable
data class AuthSessionDto(
    val user: AuthUserDto,
    val token: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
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
    val second: Int = 0,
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

/** `CalendarItem` (event or task) — the P0 agenda only reads identity + summary. */
@Serializable
data class CalendarItemDto(
    val uid: String,
    val kind: String,
    val summary: String? = null,
    val description: String? = null,
    val location: String? = null,
    val status: String? = null,
    val dtstart: CalTimeDto? = null,
    val dtend: CalTimeDto? = null,
    val due: CalTimeDto? = null,
    val duration: String? = null,
)

/** `GET /api/calendar/:key` → `data` (`{calendar: toCollection(href, href), items}`). */
@Serializable
data class ItemListDto(
    val calendar: CalendarCollectionDto,
    val items: List<CalendarItemDto>,
)
