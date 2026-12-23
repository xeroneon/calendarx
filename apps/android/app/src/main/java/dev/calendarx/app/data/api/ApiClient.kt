package dev.calendarx.app.data.api

import dev.calendarx.app.domain.OriginRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * P0 API client for the existing cookie-authed API routes.
 *
 * Login returns the session token in the JSON body (`POST /api/auth/login`); P0 stores it
 * encrypted and sends it as `Cookie: cx_session=...`. P1 replaces this bridge with a Bearer
 * device token on `/api/v1`. Every failure is an [ApiResult.Err] with a readable message —
 * no caller can mistake a failed fetch for an empty calendar.
 */
class ApiClient(
    private val http: OkHttpClient = defaultHttpClient(),
) {

    suspend fun probeHealth(origin: String): ApiResult<HealthDataDto> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$origin/api/health")
            .header("Accept", "application/json")
            .get()
            .build()
        when (val result = execute<HealthDataDto>(request)) {
            is ApiResult.Ok -> {
                val failure = OriginRules.healthFailure(result.value.name)
                if (failure != null) ApiResult.Err(failure, code = "not_calendarx") else result
            }
            is ApiResult.Err -> result
        }
    }

    suspend fun login(origin: String, email: String, password: String): ApiResult<AuthSessionDto> =
        withContext(Dispatchers.IO) {
            val body = ApiJson.encodeToString(LoginRequest(email.trim(), password))
                .toRequestBody(JsonMediaType)
            val request = Request.Builder()
                .url("$origin/api/auth/login")
                .header("Accept", "application/json")
                .post(body)
                .build()
            execute<AuthSessionDto>(request)
        }

    suspend fun listCalendars(
        origin: String,
        sessionToken: String,
    ): ApiResult<List<CalendarCollectionDto>> = withContext(Dispatchers.IO) {
        val request = authorized("$origin/api/calendar", sessionToken)
        when (val result = execute<CalendarListDto>(request)) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.calendars)
            is ApiResult.Err -> result
        }
    }

    /** Items in one collection — the natural source of `summary` for occurrence rows. */
    suspend fun listItems(
        origin: String,
        sessionToken: String,
        calendarKey: String,
    ): ApiResult<List<CalendarItemDto>> = withContext(Dispatchers.IO) {
        val request = authorized("$origin/api/calendar/${encodeSegment(calendarKey)}", sessionToken)
        when (val result = execute<ItemListDto>(request)) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.items)
            is ApiResult.Err -> result
        }
    }

    suspend fun occurrences(
        origin: String,
        sessionToken: String,
        calendarKey: String,
        startIso: String,
        endIso: String,
    ): ApiResult<List<OccurrenceDto>> = withContext(Dispatchers.IO) {
        val segment = encodeSegment(calendarKey)
        val url = "$origin/api/calendar/$segment/occurrences" +
            "?start=${encodeSegment(startIso)}&end=${encodeSegment(endIso)}"
        val request = authorized(url, sessionToken)
        when (val result = execute<OccurrenceListDto>(request)) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.occurrences)
            is ApiResult.Err -> result
        }
    }

    private fun authorized(url: String, sessionToken: String): Request =
        Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            // P0 bridge only: the existing server authenticates the API routes by the cx_session cookie.
            .header("Cookie", "$SESSION_COOKIE=$sessionToken")
            .get()
            .build()

    private inline fun <reified T> execute(request: Request): ApiResult<T> {
        return try {
            http.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val envelope = runCatching { ApiJson.decodeFromString<ApiEnvelope<T>>(raw) }.getOrNull()
                val data = envelope?.takeIf { it.ok }?.data
                if (response.isSuccessful && data != null) {
                    ApiResult.Ok(data)
                } else {
                    val err = envelope?.error
                    val fallback = if (raw.isBlank()) {
                        "Server returned HTTP ${response.code} with an empty body."
                    } else {
                        "Server returned HTTP ${response.code}."
                    }
                    ApiResult.Err(
                        message = err?.message ?: fallback,
                        code = err?.code,
                        httpStatus = response.code,
                    )
                }
            }
        } catch (e: IOException) {
            ApiResult.Err("Could not reach the server: ${e.message ?: "network error"}")
        } catch (e: Exception) {
            ApiResult.Err("Unexpected error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    companion object {
        const val SESSION_COOKIE = "cx_session"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        private fun encodeSegment(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
