package dev.calendarx.app.domain

import dev.calendarx.app.data.api.ApiResult

/** Result of a write call: success, server/network failure, or expired session (401). */
sealed interface WriteOutcome {
    data object Success : WriteOutcome
    data class Failed(val message: String, val offline: Boolean) : WriteOutcome
    data object AuthExpired : WriteOutcome
}

fun ApiResult<*>.toWriteOutcome(): WriteOutcome = when (this) {
    is ApiResult.Ok -> WriteOutcome.Success
    is ApiResult.Err -> when {
        httpStatus == 401 || code == "auth_required" -> WriteOutcome.AuthExpired
        code == "network" -> WriteOutcome.Failed(message, offline = true)
        else -> WriteOutcome.Failed(message, offline = false)
    }
}
