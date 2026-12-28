package dev.calendarx.app.data.api

import dev.calendarx.app.domain.WriteFields
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Maps the pure editor payload onto the server's `CalendarItem` write shape.
 * Unset optional fields stay absent (kotlinx `encodeDefaults = false` +
 * `explicitNulls = false`); an explicit `JsonNull` clears a stored recurrence or
 * completion timestamp on PATCH, because the server merges `{...base, ...patchBody}`.
 */
fun WriteFields.toWriteRequest(): ItemWriteRequest {
    val recurrenceJson: JsonElement? = when {
        recurrence != null -> WriteJson.encodeToJsonElement(RecurrenceDto.serializer(), recurrence)
        clearRecurrence -> JsonNull
        else -> null
    }
    val dueJson: JsonElement? = when {
        due != null -> WriteJson.encodeToJsonElement(CalTimeDto.serializer(), due)
        clearDue -> JsonNull
        else -> null
    }
    val completedJson: JsonElement? = if (clearCompleted) JsonNull else null
    val geoJson: JsonElement? = when {
        geo != null -> WriteJson.encodeToJsonElement(GeoDto.serializer(), geo)
        clearGeo -> JsonNull
        else -> null
    }
    return ItemWriteRequest(
        kind = kind,
        summary = summary,
        description = description,
        location = location,
        geo = geoJson,
        dtstart = dtstart,
        due = dueJson,
        duration = duration,
        status = status,
        percentComplete = percentComplete,
        completed = completedJson,
        recurrence = recurrenceJson,
        attendees = attendees,
        alarms = alarms,
        scope = scope,
        occurrenceStart = occurrenceStart,
    )
}

/** Task checkbox PATCH: `{status, percentComplete}` (+ null completed when un-completing). */
fun taskCompletionRequest(complete: Boolean): ItemWriteRequest = ItemWriteRequest(
    status = if (complete) "COMPLETED" else "NEEDS-ACTION",
    percentComplete = if (complete) 100 else 0,
    completed = if (complete) null else JsonNull,
)
