package dev.calendarx.app.domain

import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.cache.CachedSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * One user write captured as data so it can be applied optimistically, retried, and
 * replayed over a later server snapshot. Calendar key is the collection the row lives in.
 */
sealed interface WriteAction {
    val calendarKey: String

    data class Create(override val calendarKey: String, val draft: EditorDraft) : WriteAction

    data class Edit(override val calendarKey: String, val uid: String, val draft: EditorDraft) : WriteAction {
        val useScopeThis: Boolean get() = draft.scopeThis && draft.canChooseScope
    }

    data class Delete(override val calendarKey: String, val uid: String) : WriteAction

    data class ToggleTask(
        override val calendarKey: String,
        val uid: String,
        val complete: Boolean,
    ) : WriteAction
}

data class PendingWrite(
    val id: Long,
    val action: WriteAction,
    val createdAt: Long = 0L,
)

/** Server confirmation for one write: the item the server returned, or the deleted uid. */
sealed interface ServerWriteResult {
    data class Upsert(
        val item: CalendarItemDto,
        val etag: String? = null,
        val scope: String? = null,
        val replacedOccurrence: CalTimeDto? = null,
    ) : ServerWriteResult

    data class Deleted(val uid: String) : ServerWriteResult
}

/**
 * Optimistic write state machine:
 *
 *   confirmed  — last server/cache truth (what sync may replace)
 *   pending    — in-flight actions, ordered by id and folded over `confirmed`
 *   visible    — `confirmed` + pending actions; this is what every screen renders
 *   seq        — monotonic generation used to drop stale pull/refresh results
 *
 * Transitions are pure: [begin] applies an action locally and returns its id,
 * [confirm] reconciles the server's returned item and drops the pending action,
 * [rollback] removes only the failed action (newer pending actions stay applied),
 * and [applyPull]/[applyCollection] accept server truth only when it is not older
 * than a confirmed write for that collection. Keeping confirmed and visible
 * separate means rollback and stale-sync rejection never need to guess which rows
 * were optimistic.
 */
data class OptimisticState(
    val confirmed: CachedSnapshot? = null,
    val pending: List<PendingWrite> = emptyList(),
    val visible: CachedSnapshot? = null,
    val nextId: Long = 1L,
    val seq: Long = 0L,
    val collectionSeq: Map<String, Long> = emptyMap(),
)

data class BeginResult(val state: OptimisticState, val id: Long)

class OptimisticWriteMachine(private val zone: ZoneId) {

    fun start(snapshot: CachedSnapshot? = null): OptimisticState =
        OptimisticState(confirmed = snapshot, visible = snapshot)

    /** Cold-cache load: adopt the cached server snapshot while keeping in-flight actions. */
    fun adopt(state: OptimisticState, snapshot: CachedSnapshot): OptimisticState =
        rebuild(snapshot, state.pending, state.seq, state.nextId, state.collectionSeq)

    fun begin(state: OptimisticState, action: WriteAction, now: Long = 0L): BeginResult {
        val id = state.nextId
        val kept = state.pending.filterNot { supersedes(action, it.action) }
        val pending = kept + PendingWrite(id, action, now)
        val seq = state.seq + 1L
        return BeginResult(
            rebuild(state.confirmed, pending, seq, id + 1L, state.collectionSeq),
            id,
        )
    }

    /**
     * Reconcile a successful server write. If this id was already superseded/rolled
     * back, the late result is ignored — a stale write can never undo a newer one.
     */
    fun confirm(state: OptimisticState, id: Long, result: ServerWriteResult): OptimisticState {
        val op = state.pending.firstOrNull { it.id == id } ?: return state
        val confirmed = applyServerResult(state.confirmed, op, result)
        val pending = state.pending.filterNot { it.id == id }
        val seq = state.seq + 1L
        val collectionSeq = state.collectionSeq + (op.action.calendarKey to seq)
        return rebuild(confirmed, pending, seq, state.nextId, collectionSeq)
    }

    /**
     * Roll back exactly one failed action. Removing it from pending and re-folding the
     * rest over `confirmed` restores the last confirmed row without touching newer
     * writes; a superseded/unknown id is a no-op.
     */
    fun rollback(state: OptimisticState, id: Long): OptimisticState {
        if (state.pending.none { it.id == id }) return state
        val pending = state.pending.filterNot { it.id == id }
        return rebuild(state.confirmed, pending, state.seq + 1L, state.nextId, state.collectionSeq)
    }

    /**
     * A full pull started at [startedSeq]. Pending actions re-fold over it so an
     * overlapping refresh never flickers an optimistic row back. Collections whose
     * write confirmed after the pull began keep that confirmed server truth.
     */
    fun applyPull(state: OptimisticState, snapshot: CachedSnapshot, startedSeq: Long): OptimisticState {
        val preserved = state.collectionSeq.filterValues { it > startedSeq }.keys
        val base = state.confirmed
        val merged = if (preserved.isEmpty() || base == null) {
            snapshot
        } else {
            val items = snapshot.items.toMutableMap()
            val occurrences = snapshot.occurrences.toMutableMap()
            for (key in preserved) {
                items[key] = base.items[key].orEmpty()
                occurrences[key] = base.occurrences[key].orEmpty()
            }
            snapshot.copy(items = items, occurrences = occurrences)
        }
        return rebuild(merged, state.pending, state.seq + 1L, state.nextId, state.collectionSeq)
    }

    /**
     * Background collection refresh from a request started at [startedSeq]. Older
     * than a confirmed write in that collection → ignored so the server item from the
     * write stays on screen until a newer refresh lands.
     */
    fun applyCollection(
        state: OptimisticState,
        calendarKey: String,
        startedSeq: Long,
        items: List<CalendarItemDto>,
        occurrences: List<OccurrenceDto>,
        syncedAt: Long,
    ): OptimisticState {
        if ((state.collectionSeq[calendarKey] ?: 0L) > startedSeq) return state
        val base = state.confirmed ?: return state
        val merged = base.copy(
            items = base.items + (calendarKey to items),
            occurrences = base.occurrences + (calendarKey to occurrences),
            lastSyncedAt = maxOf(base.lastSyncedAt ?: 0L, syncedAt),
        )
        return rebuild(merged, state.pending, state.seq + 1L, state.nextId, state.collectionSeq)
    }

    fun pendingCollections(state: OptimisticState): Set<String> =
        state.pending.map { it.action.calendarKey }.toSet()

    private fun rebuild(
        confirmed: CachedSnapshot?,
        pending: List<PendingWrite>,
        seq: Long,
        nextId: Long,
        collectionSeq: Map<String, Long>,
    ): OptimisticState {
        val visible = pending.sortedBy { it.id }.fold(confirmed) { snap, op -> applyPending(snap, op) }
        return OptimisticState(
            confirmed = confirmed,
            pending = pending,
            visible = visible,
            nextId = nextId,
            seq = seq,
            collectionSeq = collectionSeq,
        )
    }

    /* ---------------- optimistic apply ---------------- */

    private fun applyPending(snapshot: CachedSnapshot?, op: PendingWrite): CachedSnapshot? {
        val snap = snapshot ?: return null
        val key = op.action.calendarKey
        val previewUid = previewUid(op.id)
        return when (val action = op.action) {
            is WriteAction.Create -> {
                val item = itemFromDraft(action.draft, previewUid, null)
                val items = replaceItem(snap.items[key].orEmpty(), item)
                val occurrences = if (action.draft.kind == "event") {
                    replaceOccurrenceForUid(snap.occurrences[key].orEmpty(), previewUid, occurrenceFromDraft(action.draft, previewUid))
                } else {
                    snap.occurrences[key].orEmpty()
                }
                snap.copy(
                    items = snap.items + (key to items),
                    occurrences = snap.occurrences + (key to occurrences),
                )
            }
            is WriteAction.Edit -> applyEdit(
                snap = snap,
                calendarKey = key,
                uid = action.uid,
                draft = action.draft,
                previewUid = previewUid,
                useScopeThis = action.useScopeThis,
            )
            is WriteAction.Delete -> {
                val items = snap.items[key].orEmpty().filterNot { it.uid == action.uid }
                val occurrences = snap.occurrences[key].orEmpty().filterNot { it.uid == action.uid }
                snap.copy(
                    items = snap.items + (key to items),
                    occurrences = snap.occurrences + (key to occurrences),
                )
            }
            is WriteAction.ToggleTask -> {
                val existing = snap.item(key, action.uid) ?: return snap
                val toggled = existing.copy(
                    status = if (action.complete) "COMPLETED" else "NEEDS-ACTION",
                    percentComplete = if (action.complete) 100 else 0,
                    completed = if (action.complete) existing.completed else null,
                )
                snap.copy(items = snap.items + (key to replaceItem(snap.items[key].orEmpty(), toggled)))
            }
        }
    }

    private fun applyEdit(
        snap: CachedSnapshot,
        calendarKey: String,
        uid: String,
        draft: EditorDraft,
        previewUid: String,
        useScopeThis: Boolean,
    ): CachedSnapshot {
        val existing = snap.item(calendarKey, uid)
        val items = snap.items[calendarKey].orEmpty()
        val occurrences = snap.occurrences[calendarKey].orEmpty()
        if (useScopeThis) {
            // Split series: master stays, edited occurrence becomes a detached event.
            val master = existing ?: itemFromDraft(draft, uid, null)
            val detached = itemFromDraft(draft, previewUid, null).copy(recurrence = null)
            val newItems = replaceItem(items.filterNot { it.uid == previewUid }, master)
                .let { replaceItem(it, detached) }
            val target = draft.occurrenceStart
            val masterOccurrences = occurrences.filterNot { it.uid == uid && matchesOccurrenceStart(it, target) }
            val newOccurrences = replaceOccurrenceForUid(masterOccurrences, previewUid, occurrenceFromDraft(draft, previewUid))
            return snap.copy(
                items = snap.items + (calendarKey to newItems),
                occurrences = snap.occurrences + (calendarKey to newOccurrences),
            )
        }
        val optimistic = itemFromDraft(draft, uid, existing)
        val newItems = replaceItem(items, optimistic)
        val newOccurrences = updateOccurrencesForEdit(occurrences, uid, existing, draft)
        return snap.copy(
            items = snap.items + (calendarKey to newItems),
            occurrences = snap.occurrences + (calendarKey to newOccurrences),
        )
    }

    /* ---------------- server reconciliation ---------------- */

    private fun applyServerResult(
        confirmed: CachedSnapshot?,
        op: PendingWrite,
        result: ServerWriteResult,
    ): CachedSnapshot? {
        val base = confirmed ?: return null
        val action = op.action
        val key = action.calendarKey
        val items = base.items[key].orEmpty()
        val occurrences = base.occurrences[key].orEmpty()
        return when (result) {
            is ServerWriteResult.Deleted -> {
                val uid = result.uid
                base.copy(
                    items = base.items + (key to items.filterNot { it.uid == uid }),
                    occurrences = base.occurrences + (key to occurrences.filterNot { it.uid == uid }),
                )
            }
            is ServerWriteResult.Upsert -> when (action) {
                is WriteAction.Create -> {
                    val preview = previewUid(op.id)
                    val serverUid = result.item.uid
                    val newItems = replaceItem(items.filterNot { it.uid == preview }, result.item)
                    val newOccurrences = if (action.draft.kind == "event") {
                        replaceOccurrenceForUid(
                            occurrences.filterNot { it.uid == preview },
                            serverUid,
                            occurrenceFromDraft(action.draft, serverUid),
                        )
                    } else {
                        occurrences.filterNot { it.uid == preview }
                    }
                    base.copy(
                        items = base.items + (key to newItems),
                        occurrences = base.occurrences + (key to newOccurrences),
                    )
                }
                is WriteAction.Edit -> {
                    if (action.useScopeThis || result.scope == "this") {
                        val preview = previewUid(op.id)
                        val oldMasterOccurrences = occurrences
                            .filterNot { it.uid == preview || it.uid == result.item.uid }
                            .filterNot {
                                it.uid == action.uid &&
                                    matchesOccurrenceStart(it, result.replacedOccurrence ?: action.draft.occurrenceStart)
                            }
                        val detachedOccurrence = occurrenceFromDraft(action.draft, result.item.uid)
                        base.copy(
                            items = base.items + (key to replaceItem(items.filterNot { it.uid == preview }, result.item)),
                            occurrences = base.occurrences + (
                                key to (oldMasterOccurrences.filterNot { it.uid == result.item.uid } + detachedOccurrence)
                            ),
                        )
                    } else {
                        val existing = base.item(key, action.uid)
                        val newItems = replaceItem(items, result.item)
                        val newOccurrences = updateOccurrencesForEdit(occurrences, action.uid, existing, action.draft)
                        base.copy(
                            items = base.items + (key to newItems),
                            occurrences = base.occurrences + (key to newOccurrences),
                        )
                    }
                }
                is WriteAction.ToggleTask -> base.copy(
                    items = base.items + (key to replaceItem(items, result.item)),
                )
                is WriteAction.Delete -> base
            }
        }
    }

    /* ---------------- item / occurrence helpers ---------------- */

    private fun itemFromDraft(draft: EditorDraft, uid: String, base: CalendarItemDto?): CalendarItemDto {
        val fields = EditorRules.buildWriteFields(draft, zone)
        val src = base ?: CalendarItemDto(uid = uid, kind = draft.kind)
        return if (draft.kind == "task") {
            src.copy(
                uid = uid,
                kind = "task",
                summary = fields.summary,
                description = fields.description,
                location = fields.location,
                due = if (fields.clearDue) null else fields.due ?: src.due,
                status = fields.status ?: src.status,
                percentComplete = fields.percentComplete ?: src.percentComplete,
                completed = if (fields.clearCompleted) null else src.completed,
                recurrence = if (fields.clearRecurrence) null else fields.recurrence ?: src.recurrence,
            )
        } else {
            src.copy(
                uid = uid,
                kind = "event",
                summary = fields.summary,
                description = fields.description,
                location = fields.location,
                dtstart = fields.dtstart ?: src.dtstart,
                dtend = null,
                duration = fields.duration ?: src.duration,
                recurrence = if (fields.clearRecurrence) null else fields.recurrence ?: src.recurrence,
                attendees = fields.attendees,
                alarms = fields.alarms,
                geo = if (fields.clearGeo) null else fields.geo ?: src.geo,
            )
        }
    }

    private fun updateOccurrencesForEdit(
        occurrences: List<OccurrenceDto>,
        uid: String,
        existing: CalendarItemDto?,
        draft: EditorDraft,
    ): List<OccurrenceDto> {
        if (draft.kind == "task") return occurrences
        val others = occurrences.filterNot { it.uid == uid }
        val own = occurrences.filter { it.uid == uid }
        val recurring = draft.freq != RecurChoice.NONE
        val wasRecurring = existing?.recurrence != null
        if (recurring && wasRecurring) {
            val oldStart = existing?.dtstart?.let { calInstant(it) }
            val newStart = draftStartInstant(draft)
            if (oldStart != null && newStart != null && oldStart.epochSecond != newStart.epochSecond) {
                val deltaMillis = (newStart.toEpochMilli() - oldStart.toEpochMilli())
                return others + own.map { shiftOccurrence(it, deltaMillis) }
            }
            return occurrences
        }
        val built = occurrenceFromDraft(draft, uid)
        return others + built
    }

    private fun occurrenceFromDraft(draft: EditorDraft, uid: String): OccurrenceDto {
        val date = draft.date ?: LocalDate.of(1970, 1, 1)
        val allDay = draft.allDay
        val start = if (allDay) {
            date.atStartOfDay(zone).toInstant()
        } else {
            date.atTime(draft.time.withSecond(0).withNano(0)).atZone(zone).toInstant()
        }
        val end = if (allDay) {
            date.plusDays(1).atStartOfDay(zone).toInstant()
        } else {
            start.plusSeconds(draft.durationMinutes.coerceAtLeast(1) * 60L)
        }
        return OccurrenceDto(
            uid = uid,
            startUtc = isoSeconds(start),
            endUtc = isoSeconds(end),
            startLocal = if (allDay) {
                date.toString()
            } else {
                "%04d-%02d-%02dT%02d:%02d".format(
                    date.year, date.monthValue, date.dayOfMonth, draft.time.hour, draft.time.minute,
                )
            },
            allDay = allDay,
        )
    }

    private fun draftStartInstant(draft: EditorDraft): Instant? {
        val date = draft.date ?: return null
        return if (draft.allDay) date.atStartOfDay(zone).toInstant()
        else date.atTime(draft.time.withSecond(0).withNano(0)).atZone(zone).toInstant()
    }

    private fun calInstant(cal: CalTimeDto): Instant? {
        val d = cal.date ?: return null
        val date = runCatching { LocalDate.of(d.year, d.month, d.day) }.getOrNull() ?: return null
        val t = cal.time
        return when (cal.kind) {
            "date" -> date.atStartOfDay(zone).toInstant()
            "utc" -> LocalDateTime.of(
                date,
                LocalTime.of((t?.hour ?: 0).coerceIn(0, 23), (t?.minute ?: 0).coerceIn(0, 59)),
            ).toInstant(ZoneOffset.UTC)
            else -> date.atTime((t?.hour ?: 0).coerceIn(0, 23), (t?.minute ?: 0).coerceIn(0, 59))
                .atZone(zone).toInstant()
        }
    }

    private fun matchesOccurrenceStart(occ: OccurrenceDto, target: CalTimeDto?): Boolean {
        if (target == null) return false
        if (occ.recurrenceId == target) return true
        val targetInstant = calInstant(target) ?: return false
        val occInstant = runCatching { Instant.parse(occ.startUtc) }.getOrNull() ?: return false
        return targetInstant.epochSecond == occInstant.epochSecond
    }

    private fun shiftOccurrence(occ: OccurrenceDto, deltaMillis: Long): OccurrenceDto {
        val start = runCatching { Instant.parse(occ.startUtc) }.getOrNull() ?: return occ
        val end = runCatching { Instant.parse(occ.endUtc) }.getOrNull() ?: start
        val newStart = start.plusMillis(deltaMillis)
        val newEnd = end.plusMillis(deltaMillis)
        val local = if (occ.allDay) {
            newStart.atZone(zone).toLocalDate().toString()
        } else {
            val z = newStart.atZone(zone)
            "%04d-%02d-%02dT%02d:%02d".format(z.year, z.monthValue, z.dayOfMonth, z.hour, z.minute)
        }
        return occ.copy(
            startUtc = isoSeconds(newStart),
            endUtc = isoSeconds(newEnd),
            startLocal = local,
        )
    }

    private fun replaceItem(items: List<CalendarItemDto>, item: CalendarItemDto): List<CalendarItemDto> =
        if (items.any { it.uid == item.uid }) {
            items.map { if (it.uid == item.uid) item else it }
        } else {
            items + item
        }

    private fun replaceOccurrenceForUid(
        occurrences: List<OccurrenceDto>,
        uid: String,
        occurrence: OccurrenceDto,
    ): List<OccurrenceDto> = occurrences.filterNot { it.uid == uid } + occurrence

    private fun isoSeconds(instant: Instant): String = Instant.ofEpochSecond(instant.epochSecond).toString()

    private fun supersedes(new: WriteAction, old: WriteAction): Boolean {
        if (new.calendarKey != old.calendarKey) return false
        return when (new) {
            is WriteAction.Delete -> when (old) {
                is WriteAction.Edit -> old.uid == new.uid
                is WriteAction.ToggleTask -> old.uid == new.uid
                is WriteAction.Delete -> old.uid == new.uid
                else -> false
            }
            is WriteAction.Edit -> when (old) {
                is WriteAction.Edit -> old.uid == new.uid
                is WriteAction.ToggleTask -> old.uid == new.uid
                else -> false
            }
            is WriteAction.ToggleTask -> old is WriteAction.ToggleTask && old.uid == new.uid
            is WriteAction.Create -> false
        }
    }

    companion object {
        fun previewUid(id: Long): String = "local-pending-$id"
    }
}
