package dev.calendarx.app.data.api

import kotlinx.serialization.json.Json
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType

/** A network call either produced a value or a human-readable failure (never a silent empty). */
sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Err(
        val message: String,
        val code: String? = null,
        val httpStatus: Int? = null,
    ) : ApiResult<Nothing>
}

internal val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/** Request encoder: omit unset defaults; an explicit JsonNull still encodes as null. */
internal val WriteJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = false
}

internal val JsonMediaType: MediaType = "application/json; charset=utf-8".toMediaType()
