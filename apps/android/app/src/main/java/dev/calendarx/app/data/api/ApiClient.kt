package dev.calendarx.app.data.api

import dev.calendarx.app.domain.OriginRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * CalendarX API client for the native app: `/api/v1` with a revocable device token sent as
 * `Authorization: Bearer <token>`. The origin probe stays on `GET <origin>/api/health`.
 * Every failure is an [ApiResult.Err] with a readable message — no caller can mistake a
 * failed fetch for an empty calendar. Network failures carry `code = "network"` so the
 * UI can distinguish offline from a server error.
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

    /** `POST /api/v1/auth/login` — mints a device token labelled with [label]. */
    suspend fun login(
        origin: String,
        email: String,
        password: String,
        label: String,
    ): ApiResult<AuthSessionDto> = withContext(Dispatchers.IO) {
        postJson(
            "$origin/api/v1/auth/login",
            ApiJson.encodeToString(LoginRequest(email.trim(), password, label)),
            token = null,
        )
    }

    suspend fun signup(
        origin: String,
        email: String,
        password: String,
        label: String,
    ): ApiResult<AuthSessionDto> = withContext(Dispatchers.IO) {
        postJson(
            "$origin/api/v1/auth/signup",
            ApiJson.encodeToString(SignupRequest(email.trim(), password, label)),
            token = null,
        )
    }

    /** `POST /api/v1/auth/logout` — revokes this device's token server-side. */
    suspend fun logout(origin: String, token: String): ApiResult<LogoutDto> = withContext(Dispatchers.IO) {
        postJson("$origin/api/v1/auth/logout", "{}", token)
    }

    suspend fun me(origin: String, token: String): ApiResult<MeDto> = withContext(Dispatchers.IO) {
        execute<MeDto>(authorized("$origin/api/v1/me", token))
    }

    suspend fun listCalendars(
        origin: String,
        token: String,
    ): ApiResult<List<CalendarCollectionDto>> = withContext(Dispatchers.IO) {
        when (val result = execute<CalendarListDto>(authorized("$origin/api/v1/calendar", token))) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.calendars)
            is ApiResult.Err -> result
        }
    }

    /** Items in one collection — the natural source of `summary` for occurrence rows. */
    suspend fun listItems(
        origin: String,
        token: String,
        calendarKey: String,
    ): ApiResult<List<CalendarItemDto>> = withContext(Dispatchers.IO) {
        val request = authorized("$origin/api/v1/calendar/${encodeSegment(calendarKey)}", token)
        when (val result = execute<ItemListDto>(request)) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.items)
            is ApiResult.Err -> result
        }
    }

    suspend fun occurrences(
        origin: String,
        token: String,
        calendarKey: String,
        startIso: String,
        endIso: String,
    ): ApiResult<List<OccurrenceDto>> = withContext(Dispatchers.IO) {
        val segment = encodeSegment(calendarKey)
        val url = "$origin/api/v1/calendar/$segment/occurrences" +
            "?start=${encodeSegment(startIso)}&end=${encodeSegment(endIso)}"
        val request = authorized(url, token)
        when (val result = execute<OccurrenceListDto>(request)) {
            is ApiResult.Ok -> ApiResult.Ok(result.value.occurrences)
            is ApiResult.Err -> result
        }
    }

    /** POST /api/v1/calendar/:key/items — creates an item (server assigns a uid if absent). */
    suspend fun createItem(
        origin: String,
        token: String,
        calendarKey: String,
        request: ItemWriteRequest,
    ): ApiResult<ItemMutationDto> = withContext(Dispatchers.IO) {
        postJson(
            "$origin/api/v1/calendar/${encodeSegment(calendarKey)}/items",
            WriteJson.encodeToString(request),
            token,
        )
    }

    /** PATCH /api/v1/calendar/:key/items/:uid — merges the patch over the existing item. */
    suspend fun updateItem(
        origin: String,
        token: String,
        calendarKey: String,
        uid: String,
        request: ItemWriteRequest,
    ): ApiResult<ItemMutationDto> = withContext(Dispatchers.IO) {
        patchJson(
            "$origin/api/v1/calendar/${encodeSegment(calendarKey)}/items/${encodeSegment(uid)}",
            WriteJson.encodeToString(request),
            token,
        )
    }

    /** DELETE /api/v1/calendar/:key/items/:uid — returns the deleted uid. */
    suspend fun deleteItem(
        origin: String,
        token: String,
        calendarKey: String,
        uid: String,
    ): ApiResult<DeleteItemDto> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$origin/api/v1/calendar/${encodeSegment(calendarKey)}/items/${encodeSegment(uid)}")
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .delete()
            .build()
        execute(request)
    }

    suspend fun listConnections(origin: String, token: String): ApiResult<List<ConnectionDto>> =
        withContext(Dispatchers.IO) {
            when (val result = execute<ConnectionListDto>(
                authorized("$origin/api/v1/connections", token)
            )) {
                is ApiResult.Ok -> ApiResult.Ok(result.value.connections)
                is ApiResult.Err -> result
            }
        }

    suspend fun testConnection(
        origin: String,
        token: String,
        url: String,
        auth: String,
        username: String?,
        password: String?,
    ): ApiResult<ConnectionTestDto> = withContext(Dispatchers.IO) {
        postJson(
            "$origin/api/v1/connections/test",
            ApiJson.encodeToString(ConnectionTestRequest(url, auth, username, password)),
            token,
        )
    }

    suspend fun saveConnection(
        origin: String,
        token: String,
        name: String,
        principalUrl: String,
        auth: String,
        username: String?,
        password: String?,
    ): ApiResult<SavedConnectionDto> = withContext(Dispatchers.IO) {
        postJson(
            "$origin/api/v1/connections",
            ApiJson.encodeToString(SaveConnectionRequest(name, principalUrl, auth, username, password)),
            token,
        )
    }

    /** `GET /api/v1/push/subscription` → `data.subscription` (or null). */
    suspend fun getPushSubscription(origin: String, token: String): ApiResult<PushSubscriptionDto?> =
        withContext(Dispatchers.IO) {
            when (val result = execute<PushSubscriptionDataDto>(
                authorized("$origin/api/v1/push/subscription", token)
            )) {
                is ApiResult.Ok -> ApiResult.Ok(result.value.subscription)
                is ApiResult.Err -> result
            }
        }

    /** `PUT /api/v1/push/subscription` with `{transport:"unifiedpush", endpoint}` → 201 `{subscription}`. */
    suspend fun putPushSubscription(
        origin: String,
        token: String,
        endpoint: String,
    ): ApiResult<PushSubscriptionDto> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$origin/api/v1/push/subscription")
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .put(ApiJson.encodeToString(PushSubscriptionRequest("unifiedpush", endpoint)).toRequestBody(JsonMediaType))
            .build()
        when (val result = execute<PushSubscriptionDataDto>(request)) {
            is ApiResult.Ok -> result.value.subscription?.let { ApiResult.Ok(it) }
                ?: ApiResult.Err("Server returned no push subscription.", code = "invalid_response")
            is ApiResult.Err -> result
        }
    }

    /** `DELETE /api/v1/push/subscription` → `{removed}`. */
    suspend fun deletePushSubscription(origin: String, token: String): ApiResult<Boolean> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$origin/api/v1/push/subscription")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            when (val result = execute<PushRemovedDto>(request)) {
                is ApiResult.Ok -> ApiResult.Ok(result.value.removed)
                is ApiResult.Err -> result
            }
        }

    private fun authorized(url: String, token: String): Request =
        Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

    private suspend inline fun <reified T> postJson(
        url: String,
        json: String,
        token: String?,
    ): ApiResult<T> {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(json.toRequestBody(JsonMediaType))
        if (token != null) builder.header("Authorization", "Bearer $token")
        return execute(builder.build())
    }

    private suspend inline fun <reified T> patchJson(
        url: String,
        json: String,
        token: String,
    ): ApiResult<T> {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .patch(json.toRequestBody(JsonMediaType))
        return execute(builder.build())
    }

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
            ApiResult.Err(
                message = "Could not reach the server: ${e.message ?: "network error"}",
                code = "network",
            )
        } catch (e: Exception) {
            ApiResult.Err("Unexpected error: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    companion object {
        internal val JsonMediaType = "application/json; charset=utf-8".toMediaType()


        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        internal fun encodeSegment(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
