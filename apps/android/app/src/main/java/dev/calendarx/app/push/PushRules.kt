package dev.calendarx.app.push

import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.cache.CachedSnapshot
import dev.calendarx.app.domain.Copy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * P4 UnifiedPush rules — pure Kotlin so the distributor-selection state machine,
 * Settings row states and payload/tap parsing are JVM-tested (plan §4).
 */

/** Persisted push state owned by [PushStore]: endpoint + enabled intent + last server sync. */
data class PushLocalState(
    val endpoint: String? = null,
    val distributor: String? = null,
    val enabled: Boolean = false,
    val registeredEndpoint: String? = null,
    val registering: Boolean = false,
    val failed: Boolean = false,
)

/** Inputs to the Settings row state machine: persisted facts + live platform probes. */
data class PushUiState(
    val local: PushLocalState = PushLocalState(),
    val distributors: List<String> = emptyList(),
    val savedDistributor: String? = null,
    val notificationsGranted: Boolean = true,
)

enum class ReminderStatus { ON, OFF, NO_DISTRIBUTOR, BLOCKED, REGISTERING }

enum class ReminderActionKind {
    TURN_ON,
    TURN_OFF,
    OPEN_NOTIFICATION_SETTINGS,
    OPEN_DISTRIBUTOR_SETTINGS,
}

data class ReminderAction(val kind: ReminderActionKind, val label: String)

data class ReminderRowCopy(
    val badge: String,
    val success: Boolean,
    val sub: String,
    val actions: List<ReminderAction>,
)

enum class DistributorDecision {
    NO_DISTRIBUTOR,
    USE_SINGLE,
    USE_SAVED,
    TRY_DEFAULT,
}

data class DistributorChoice(val decision: DistributorDecision, val distributor: String? = null)

/** Server reminder payload (`push/scheduler.ts` POSTs `{title, body, eventKey?}`). */
data class ReminderPayload(val title: String, val body: String, val eventKey: String?)

sealed interface PushTapResolution {
    data class Found(
        val calendarKey: String,
        val uid: String,
        val kind: String,
        val date: LocalDate?,
    ) : PushTapResolution

    data object Missing : PushTapResolution
    data object NeedData : PushTapResolution
}

object PushRules {
    const val INSTANCE = "calendarx-main"
    const val EXTRA_EVENT_KEY = "calendarx_event_key"
    const val CHANNEL_ID = "event-reminders"
    const val ICON_NAME = "ic_stat_calendar"
    const val DEFAULT_TITLE = "CalendarX"
    const val DEFAULT_BODY = "Calendar notification"

    /**
     * Distributor-first selection, mirroring the verified Capacitor wrapper logic
     * (`CalendarXUnifiedPushPlugin.kt:35-81`): the connector's `register` only
     * broadcasts to a distributor that was already saved, so a single distributor
     * is saved explicitly; several use the saved default when present, otherwise
     * the connector's default/picker path.
     */
    fun decideDistributor(distributors: List<String>, saved: String?): DistributorChoice {
        val unique = distributors.filter { it.isNotBlank() }.distinct()
        return when {
            unique.isEmpty() -> DistributorChoice(DistributorDecision.NO_DISTRIBUTOR)
            unique.size == 1 -> DistributorChoice(DistributorDecision.USE_SINGLE, unique[0])
            saved != null && saved in unique -> DistributorChoice(DistributorDecision.USE_SAVED, saved)
            else -> DistributorChoice(DistributorDecision.TRY_DEFAULT)
        }
    }

    /** Settings notifications row state machine (design §4.10 five states). */
    fun status(ui: PushUiState): ReminderStatus {
        val local = ui.local
        if (!local.enabled) return ReminderStatus.OFF
        if (local.failed && local.endpoint.isNullOrBlank()) return ReminderStatus.OFF
        if (ui.distributors.none { it.isNotBlank() }) return ReminderStatus.NO_DISTRIBUTOR
        if (!ui.notificationsGranted) return ReminderStatus.BLOCKED
        val endpoint = local.endpoint?.takeIf { it.isNotBlank() }
            ?: return ReminderStatus.REGISTERING
        if (local.registering) return ReminderStatus.REGISTERING
        return if (local.registeredEndpoint == endpoint) ReminderStatus.ON else ReminderStatus.REGISTERING
    }

    /** Whether an endpoint must be (re-)PUT to `/api/v1/push/subscription`. */
    fun shouldRegisterOnServer(registeredEndpoint: String?, endpoint: String?): Boolean =
        !endpoint.isNullOrBlank() && endpoint.trim() != registeredEndpoint

    /** A NEW_ENDPOINT or UNREGISTERED event invalidates the previously known endpoint. */
    fun endpointChanged(previousEndpoint: String?, newEndpoint: String?): Boolean =
        (newEndpoint?.trim().orEmpty()) != (previousEndpoint?.trim().orEmpty())

    /** Parse the server's reminder JSON; missing fields fall back to CalendarX copy. */
    fun parseReminderPayload(raw: String?): ReminderPayload {
        val parsed = raw?.takeIf { it.isNotBlank() }?.let { text ->
            runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull()
        }
        return ReminderPayload(
            title = parsed?.stringField("title") ?: DEFAULT_TITLE,
            body = parsed?.stringField("body") ?: DEFAULT_BODY,
            eventKey = parsed?.stringField("eventKey"),
        )
    }

    /** Tap-intent extra (`EXTRA_EVENT_KEY`) — blank/whitespace is no key. */
    fun parseEventKey(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.stringField(name: String): String? {
        val value = this[name] as? JsonPrimitive ?: return null
        if (!value.isString) return null
        return value.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }
}

/**
 * One mapping from [ReminderStatus] to the Settings row copy + actions (design §4.10).
 * Every enum branch is covered here; composables never branch on statuses.
 */
fun ReminderStatus.copy(enabled: Boolean = true): ReminderRowCopy = when (this) {
    ReminderStatus.ON -> ReminderRowCopy(
        badge = Copy.NOTIFICATIONS_ON,
        success = true,
        sub = Copy.NOTIFICATIONS_SUB,
        actions = listOf(ReminderAction(ReminderActionKind.TURN_OFF, Copy.NOTIFICATIONS_TURN_OFF)),
    )
    ReminderStatus.OFF -> ReminderRowCopy(
        badge = Copy.NOTIFICATIONS_OFF,
        success = false,
        sub = Copy.NOTIFICATIONS_SUB,
        actions = listOf(ReminderAction(ReminderActionKind.TURN_ON, Copy.NOTIFICATIONS_TURN_ON)),
    )
    ReminderStatus.NO_DISTRIBUTOR -> ReminderRowCopy(
        badge = Copy.NOTIFICATIONS_NO_DISTRIBUTOR,
        success = false,
        sub = Copy.NOTIFICATIONS_NO_DISTRIBUTOR_SUB,
        actions = buildList {
            add(ReminderAction(ReminderActionKind.OPEN_DISTRIBUTOR_SETTINGS, Copy.NOTIFICATIONS_OPEN_DISTRIBUTOR))
            if (enabled) add(ReminderAction(ReminderActionKind.TURN_OFF, Copy.NOTIFICATIONS_TURN_OFF))
        },
    )
    ReminderStatus.BLOCKED -> ReminderRowCopy(
        badge = Copy.NOTIFICATIONS_OFF,
        success = false,
        sub = Copy.NOTIFICATIONS_BLOCKED_SUB,
        actions = buildList {
            add(ReminderAction(ReminderActionKind.OPEN_NOTIFICATION_SETTINGS, Copy.NOTIFICATIONS_OPEN_SETTINGS))
            if (enabled) add(ReminderAction(ReminderActionKind.TURN_OFF, Copy.NOTIFICATIONS_TURN_OFF))
        },
    )
    ReminderStatus.REGISTERING -> ReminderRowCopy(
        badge = Copy.NOTIFICATIONS_REGISTERING,
        success = false,
        sub = Copy.NOTIFICATIONS_SUB,
        actions = listOf(ReminderAction(ReminderActionKind.TURN_OFF, Copy.NOTIFICATIONS_TURN_OFF)),
    )
}

/**
 * Notification tap → detail sheet target. The payload carries only `eventKey` (the
 * CalDAV item uid); the item's collection and the occurrence nearest "now" (for a
 * recurring series the reminder fired for the occurrence that is about to start)
 * come from the synced snapshot.
 */
object PushDeepLinks {
    fun resolve(snapshot: CachedSnapshot?, eventKey: String?, nowMs: Long, zone: ZoneId): PushTapResolution {
        val key = PushRules.parseEventKey(eventKey) ?: return PushTapResolution.Missing
        if (snapshot == null) return PushTapResolution.NeedData
        for ((calendarKey, items) in snapshot.items) {
            val item = items.firstOrNull { it.uid == key } ?: continue
            val date = dateFor(snapshot, calendarKey, item, nowMs, zone)
            return PushTapResolution.Found(calendarKey, item.uid, item.kind, date)
        }
        return PushTapResolution.Missing
    }

    private fun dateFor(
        snapshot: CachedSnapshot,
        calendarKey: String,
        item: CalendarItemDto,
        nowMs: Long,
        zone: ZoneId,
    ): LocalDate? {
        val occurrences: List<OccurrenceDto> = snapshot.occurrences[calendarKey].orEmpty().filter { it.uid == item.uid }
        if (occurrences.isNotEmpty()) {
            val best = occurrences.minByOrNull { occ ->
                val startMs = runCatching { Instant.parse(occ.startUtc).toEpochMilli() }.getOrDefault(Long.MAX_VALUE)
                abs(startMs - nowMs)
            } ?: return null
            if (best.allDay) return runCatching { LocalDate.parse(best.startLocal.take(10)) }.getOrNull()
            return runCatching { Instant.parse(best.startUtc).atZone(zone).toLocalDate() }.getOrNull()
        }
        val calTime = item.due ?: item.dtstart ?: return null
        val ymd = calTime.date ?: return null
        return runCatching { LocalDate.of(ymd.year, ymd.month, ymd.day) }.getOrNull()
    }
}
