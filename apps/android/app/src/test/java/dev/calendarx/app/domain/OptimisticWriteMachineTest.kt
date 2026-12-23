package dev.calendarx.app.domain

import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.HmsDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.api.RecurrenceDto
import dev.calendarx.app.data.api.YmdDto
import dev.calendarx.app.data.cache.CachedSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Pure JVM tests for the optimistic write state machine (XER-873). */
class OptimisticWriteMachineTest {

    private val zone = ZoneId.of("America/Los_Angeles")
    private val machine = OptimisticWriteMachine(zone)
    private val workKey = "work"
    private val day = LocalDate.of(2026, 12, 22)

    private val calUtc = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(17, 0, 0))
    private val occRecurrence1 = CalTimeDto("utc", YmdDto(2026, 12, 21), HmsDto(17, 0, 0))
    private val occRecurrence2 = CalTimeDto("utc", YmdDto(2026, 12, 28), HmsDto(17, 0, 0))

    private val taskTodo = CalendarItemDto(
        uid = "task-1",
        kind = "task",
        summary = "Send invoice",
        status = "NEEDS-ACTION",
        percentComplete = 0,
        due = CalTimeDto("date", YmdDto(2026, 12, 22), null),
    )

    private val eventOne = CalendarItemDto(
        uid = "evt-1",
        kind = "event",
        summary = "Design review",
        location = "Room 2",
        dtstart = calUtc,
        duration = "PT1H",
    )

    private val recurringMaster = CalendarItemDto(
        uid = "series-1",
        kind = "event",
        summary = "Standup",
        dtstart = CalTimeDto("utc", YmdDto(2026, 12, 21), HmsDto(17, 0, 0)),
        duration = "PT30M",
        recurrence = RecurrenceDto("WEEKLY", interval = 1),
    )

    private val eventOccurrence = OccurrenceDto(
        uid = "evt-1",
        startUtc = "2026-12-22T17:00:00Z",
        endUtc = "2026-12-22T18:00:00Z",
        startLocal = "2026-12-22T09:00",
        allDay = false,
    )

    private val seriesOccurrence1 = OccurrenceDto(
        uid = "series-1",
        startUtc = "2026-12-21T17:00:00Z",
        endUtc = "2026-12-21T17:30:00Z",
        startLocal = "2026-12-21T09:00",
        allDay = false,
        recurrenceId = occRecurrence1,
    )

    private val seriesOccurrence2 = OccurrenceDto(
        uid = "series-1",
        startUtc = "2026-12-28T17:00:00Z",
        endUtc = "2026-12-28T17:30:00Z",
        startLocal = "2026-12-28T09:00",
        allDay = false,
        recurrenceId = occRecurrence2,
    )

    private fun baseSnapshot(): CachedSnapshot = CachedSnapshot(
        collections = listOf(CalendarCollectionDto(workKey, "Work", "#1A73E8")),
        items = mapOf(workKey to listOf(taskTodo, eventOne, recurringMaster)),
        occurrences = mapOf(workKey to listOf(eventOccurrence, seriesOccurrence1, seriesOccurrence2)),
        windowStart = LocalDate.of(2026, 12, 15),
        windowEnd = LocalDate.of(2027, 1, 15),
        lastSyncedAt = 1_000L,
    )

    private fun eventDraft(
        title: String = "Lunch",
        date: LocalDate = day,
        time: LocalTime = LocalTime.of(12, 0),
        durationMinutes: Int = 60,
        existingUid: String? = null,
        freq: RecurChoice = RecurChoice.NONE,
        byday: Set<String> = emptySet(),
        scopeThis: Boolean = false,
        occurrenceStart: CalTimeDto? = null,
    ): EditorDraft = EditorDraft(
        kind = "event",
        calendarKey = workKey,
        title = title,
        allDay = false,
        date = date,
        time = time,
        durationMinutes = durationMinutes,
        completed = false,
        location = "Cafe",
        attendeesText = "",
        description = "",
        freq = freq,
        interval = 1,
        byday = byday,
        alarms = emptySet(),
        scopeThis = scopeThis,
        occurrenceStart = occurrenceStart,
        existingUid = existingUid,
    )

    private fun serverEvent(
        uid: String,
        summary: String,
        dtstart: CalTimeDto = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(20, 0, 0)),
        duration: String = "PT1H",
    ): CalendarItemDto = CalendarItemDto(
        uid = uid,
        kind = "event",
        summary = summary,
        location = "Cafe",
        dtstart = dtstart,
        duration = duration,
    )

    @Test
    fun createEventAppliesImmediatelyWithLocalUidThenReconcilesServerUid() {
        val base = baseSnapshot()
        val start = machine.start(base)
        val begun = machine.begin(start, WriteAction.Create(workKey, eventDraft()))

        val visible = begun.state.visible!!
        val previewUid = OptimisticWriteMachine.previewUid(begun.id)
        val created = visible.item(workKey, previewUid)
        assertNotNull(created)
        assertEquals("Lunch", created!!.summary)
        assertTrue(visible.occurrences[workKey].orEmpty().any { it.uid == previewUid && it.startUtc == "2026-12-22T20:00:00Z" })
        assertNull(begun.state.confirmed?.item(workKey, previewUid))
        assertTrue(begun.state.confirmed == base)

        val server = serverEvent("srv-evt-1", "Lunch")
        val confirmed = machine.confirm(
            begun.state,
            begun.id,
            ServerWriteResult.Upsert(server, etag = "\"1\""),
        )
        val items = confirmed.visible!!.items[workKey].orEmpty()
        assertTrue(items.any { it.uid == "srv-evt-1" })
        assertFalse(items.any { it.uid == previewUid })
        assertFalse(confirmed.visible!!.occurrences[workKey].orEmpty().any { it.uid == previewUid })
        assertTrue(confirmed.visible!!.occurrences[workKey].orEmpty().any { it.uid == "srv-evt-1" })
        assertEquals("srv-evt-1", confirmed.confirmed?.item(workKey, "srv-evt-1")?.uid)
        assertTrue(confirmed.pending.isEmpty())
    }

    @Test
    fun createTaskAppliesImmediatelyAndReconcilesWithoutOccurrence() {
        val base = baseSnapshot()
        val draft = eventDraft(title = "Buy milk", time = LocalTime.of(17, 0)).copy(
            kind = "task",
            location = "",
        )
        val begun = machine.begin(machine.start(base), WriteAction.Create(workKey, draft))
        val previewUid = OptimisticWriteMachine.previewUid(begun.id)
        val preview = begun.state.visible!!.item(workKey, previewUid)
        assertNotNull(preview)
        assertEquals("task", preview!!.kind)
        assertEquals("NEEDS-ACTION", preview.status)
        assertFalse(begun.state.visible!!.occurrences[workKey].orEmpty().any { it.uid == previewUid })

        val serverTask = taskTodo.copy(uid = "srv-task-1", summary = "Buy milk", due = preview.due)
        val confirmed = machine.confirm(
            begun.state,
            begun.id,
            ServerWriteResult.Upsert(serverTask),
        )
        assertNotNull(confirmed.visible!!.item(workKey, "srv-task-1"))
        assertNull(confirmed.visible!!.item(workKey, previewUid))
        assertTrue(confirmed.pending.isEmpty())
    }

    @Test
    fun editEventUpdatesItemAndOccurrenceImmediatelyAndReconcilesServerTruth() {
        val base = baseSnapshot()
        val draft = eventDraft(
            title = "Design review v2",
            time = LocalTime.of(10, 30),
            durationMinutes = 90,
            existingUid = "evt-1",
        )
        val begun = machine.begin(machine.start(base), WriteAction.Edit(workKey, "evt-1", draft))

        val visibleItem = begun.state.visible!!.item(workKey, "evt-1")!!
        assertEquals("Design review v2", visibleItem.summary)
        assertEquals("PT90M", visibleItem.duration)
        val moved = begun.state.visible!!.occurrences[workKey].orEmpty().first { it.uid == "evt-1" }
        assertEquals("2026-12-22T18:30:00Z", moved.startUtc)
        assertEquals("2026-12-22T20:00:00Z", moved.endUtc)
        assertEquals("Design review", begun.state.confirmed!!.item(workKey, "evt-1")!!.summary)
        assertEquals("2026-12-22T17:00:00Z", begun.state.confirmed!!.occurrences[workKey].orEmpty().first { it.uid == "evt-1" }.startUtc)

        val server = serverEvent("evt-1", "Design review v2", dtstart = CalTimeDto("utc", YmdDto(2026, 12, 22), HmsDto(18, 30, 0)), duration = "PT90M")
        val confirmed = machine.confirm(begun.state, begun.id, ServerWriteResult.Upsert(server))
        assertEquals("Design review v2", confirmed.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("2026-12-22T18:30:00Z", confirmed.visible!!.occurrences[workKey].orEmpty().first { it.uid == "evt-1" }.startUtc)
        assertEquals(server, confirmed.confirmed!!.item(workKey, "evt-1"))
        assertTrue(confirmed.pending.isEmpty())
    }

    @Test
    fun deleteRemovesRowImmediatelyAndRollsBackOnFailure() {
        val base = baseSnapshot()
        val begun = machine.begin(machine.start(base), WriteAction.Delete(workKey, "evt-1"))
        assertNull(begun.state.visible!!.item(workKey, "evt-1"))
        assertFalse(begun.state.visible!!.occurrences[workKey].orEmpty().any { it.uid == "evt-1" })
        assertNotNull(begun.state.confirmed!!.item(workKey, "evt-1"))
        assertNotNull(begun.state.visible!!.item(workKey, "task-1"))

        val rolled = machine.rollback(begun.state, begun.id)
        assertNotNull(rolled.visible!!.item(workKey, "evt-1"))
        assertEquals("2026-12-22T17:00:00Z", rolled.visible!!.occurrences[workKey].orEmpty().first { it.uid == "evt-1" }.startUtc)
        assertEquals(base, rolled.visible)
        assertSame(rolled.confirmed, base)
        assertTrue(rolled.pending.isEmpty())
    }

    @Test
    fun toggleTaskFlipsImmediatelyAndReconcilesOrRollsBack() {
        val base = baseSnapshot()
        val begun = machine.begin(machine.start(base), WriteAction.ToggleTask(workKey, "task-1", complete = true))
        val toggled = begun.state.visible!!.item(workKey, "task-1")!!
        assertEquals("COMPLETED", toggled.status)
        assertEquals(100, toggled.percentComplete)
        assertEquals("NEEDS-ACTION", begun.state.confirmed!!.item(workKey, "task-1")!!.status)

        val rolled = machine.rollback(begun.state, begun.id)
        assertEquals("NEEDS-ACTION", rolled.visible!!.item(workKey, "task-1")!!.status)
        assertEquals(0, rolled.visible!!.item(workKey, "task-1")!!.percentComplete)

        val again = machine.begin(machine.start(base), WriteAction.ToggleTask(workKey, "task-1", complete = true))
        val serverTask = taskTodo.copy(status = "COMPLETED", percentComplete = 100)
        val confirmed = machine.confirm(again.state, again.id, ServerWriteResult.Upsert(serverTask))
        assertEquals("COMPLETED", confirmed.visible!!.item(workKey, "task-1")!!.status)
        assertEquals("COMPLETED", confirmed.confirmed!!.item(workKey, "task-1")!!.status)
        assertTrue(confirmed.pending.isEmpty())
    }

    @Test
    fun scopeThisEditReplacesOneOccurrenceAndReconcilesDetachedUid() {
        val base = baseSnapshot()
        val draft = eventDraft(
            title = "Standup moved",
            date = LocalDate.of(2026, 12, 21),
            time = LocalTime.of(10, 0),
            durationMinutes = 30,
            existingUid = "series-1",
            freq = RecurChoice.WEEKLY,
            byday = setOf("MO"),
            scopeThis = true,
            occurrenceStart = occRecurrence1,
        )
        val begun = machine.begin(machine.start(base), WriteAction.Edit(workKey, "series-1", draft))
        val visible = begun.state.visible!!
        val previewUid = OptimisticWriteMachine.previewUid(begun.id)
        val master = visible.item(workKey, "series-1")!!
        assertEquals("Standup", master.summary)
        assertNotNull(master.recurrence)
        val detached = visible.item(workKey, previewUid)!!
        assertEquals("Standup moved", detached.summary)
        assertNull(detached.recurrence)
        val masterOccurrences = visible.occurrences[workKey].orEmpty().filter { it.uid == "series-1" }
        assertFalse(masterOccurrences.any { it.startUtc == "2026-12-21T17:00:00Z" })
        assertTrue(masterOccurrences.any { it.startUtc == "2026-12-28T17:00:00Z" })
        val detachedOccurrence = visible.occurrences[workKey].orEmpty().first { it.uid == previewUid }
        assertEquals("2026-12-21T18:00:00Z", detachedOccurrence.startUtc)

        val serverDetached = serverEvent(
            "srv-detached-1",
            "Standup moved",
            dtstart = CalTimeDto("utc", YmdDto(2026, 12, 21), HmsDto(18, 0, 0)),
            duration = "PT30M",
        )
        val confirmed = machine.confirm(
            begun.state,
            begun.id,
            ServerWriteResult.Upsert(
                item = serverDetached,
                scope = "this",
                replacedOccurrence = occRecurrence1,
            ),
        )
        val items = confirmed.visible!!.items[workKey].orEmpty()
        assertNotNull(items.firstOrNull { it.uid == "series-1" })
        assertEquals("Standup moved", items.firstOrNull { it.uid == "srv-detached-1" }?.summary)
        assertNull(items.firstOrNull { it.uid == previewUid })
        val occ = confirmed.visible!!.occurrences[workKey].orEmpty()
        assertFalse(occ.any { it.uid == "series-1" && it.startUtc == "2026-12-21T17:00:00Z" })
        assertTrue(occ.any { it.uid == "series-1" && it.startUtc == "2026-12-28T17:00:00Z" })
        assertTrue(occ.any { it.uid == "srv-detached-1" && it.startUtc == "2026-12-21T18:00:00Z" })
        assertFalse(occ.any { it.uid == previewUid })
        assertTrue(confirmed.pending.isEmpty())
    }

    @Test
    fun failedWriteRollbackRestoresLastConfirmedWithoutTouchingConfirmedCache() {
        val base = baseSnapshot()
        val begun = machine.begin(
            machine.start(base),
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Never landed", existingUid = "evt-1")),
        )
        assertEquals("Never landed", begun.state.visible!!.item(workKey, "evt-1")!!.summary)
        assertSame(base, begun.state.confirmed)

        val rolled = machine.rollback(begun.state, begun.id)
        assertSame(base, rolled.confirmed)
        assertEquals("Design review", rolled.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals(base, rolled.visible)
        assertTrue(rolled.pending.isEmpty())
        assertTrue(rolled.collectionSeq.isEmpty())
    }

    @Test
    fun outOfOrderSupersededWriteCannotUndoANewerAction() {
        val base = baseSnapshot()
        val started = machine.start(base)
        val first = machine.begin(started, WriteAction.ToggleTask(workKey, "task-1", complete = true))
        val second = machine.begin(first.state, WriteAction.ToggleTask(workKey, "task-1", complete = false))
        assertEquals(1, second.state.pending.size)
        assertEquals(second.id, second.state.pending.single().id)
        assertEquals("NEEDS-ACTION", second.state.visible!!.item(workKey, "task-1")!!.status)

        // Late confirmation / failure for the superseded write is ignored.
        val lateConfirm = machine.confirm(
            second.state,
            first.id,
            ServerWriteResult.Upsert(taskTodo.copy(status = "COMPLETED", percentComplete = 100)),
        )
        assertEquals("NEEDS-ACTION", lateConfirm.visible!!.item(workKey, "task-1")!!.status)
        assertEquals(second.id, lateConfirm.pending.single().id)
        val lateRollback = machine.rollback(second.state, first.id)
        assertEquals("NEEDS-ACTION", lateRollback.visible!!.item(workKey, "task-1")!!.status)
        assertEquals(second.id, lateRollback.pending.single().id)

        val confirmed = machine.confirm(
            lateRollback,
            second.id,
            ServerWriteResult.Upsert(taskTodo.copy(status = "NEEDS-ACTION", percentComplete = 0)),
        )
        assertTrue(confirmed.pending.isEmpty())
        assertEquals("NEEDS-ACTION", confirmed.confirmed!!.item(workKey, "task-1")!!.status)
    }

    @Test
    fun twoEditsOnSameItemSupersedeAndRollbackOfTheNewestRestoresConfirmed() {
        val base = baseSnapshot()
        val first = machine.begin(
            machine.start(base),
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "First", existingUid = "evt-1")),
        )
        val second = machine.begin(
            first.state,
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Second", existingUid = "evt-1")),
        )
        assertEquals("Second", second.state.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals(1, second.state.pending.size)

        val staleRollback = machine.rollback(second.state, first.id)
        assertEquals("Second", staleRollback.visible!!.item(workKey, "evt-1")!!.summary)
        val rolled = machine.rollback(staleRollback, second.id)
        assertEquals("Design review", rolled.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals(base, rolled.visible)
    }

    @Test
    fun outOfOrderResultsForDifferentItemsKeepBothActions() {
        val base = baseSnapshot()
        val toggle = machine.begin(machine.start(base), WriteAction.ToggleTask(workKey, "task-1", true))
        val edit = machine.begin(
            toggle.state,
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Edited event", existingUid = "evt-1")),
        )
        // Toggle confirms first while edit is still pending; edit stays visible.
        val afterToggle = machine.confirm(
            edit.state,
            toggle.id,
            ServerWriteResult.Upsert(taskTodo.copy(status = "COMPLETED", percentComplete = 100)),
        )
        assertEquals("Edited event", afterToggle.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("COMPLETED", afterToggle.visible!!.item(workKey, "task-1")!!.status)
        assertEquals(1, afterToggle.pending.size)

        // Edit fails: rollback only the edit, the confirmed toggle remains.
        val afterEditRollback = machine.rollback(afterToggle, edit.id)
        assertEquals("Design review", afterEditRollback.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("COMPLETED", afterEditRollback.visible!!.item(workKey, "task-1")!!.status)
        assertTrue(afterEditRollback.pending.isEmpty())
    }

    @Test
    fun overlappingPullSyncDoesNotFlickerPendingWriteAndStalePullCannotClobberConfirmedWrite() {
        val base = baseSnapshot()
        val start = machine.start(base)
        val begun = machine.begin(
            start,
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Optimistic", existingUid = "evt-1")),
        )
        // Pull started before the write returns while optimistic write is pending.
        val duringPending = machine.applyPull(begun.state, base, startedSeq = start.seq)
        assertEquals("Optimistic", duringPending.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("Design review", duringPending.confirmed!!.item(workKey, "evt-1")!!.summary)

        // Write confirms on the server while that old pull was in flight / after it.
        val server = serverEvent("evt-1", "Server truth")
        val confirmed = machine.confirm(duringPending, begun.id, ServerWriteResult.Upsert(server))
        assertEquals("Server truth", confirmed.visible!!.item(workKey, "evt-1")!!.summary)

        // Late stale pull from before the confirmation must keep the confirmed server truth.
        val afterStalePull = machine.applyPull(confirmed, base, startedSeq = start.seq)
        assertEquals("Server truth", afterStalePull.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("Server truth", afterStalePull.confirmed!!.item(workKey, "evt-1")!!.summary)

        // A pull that started after the confirmation is accepted normally.
        val newer = base.copy(items = base.items + (workKey to listOf(taskTodo, serverEvent("evt-1", "Newer server"), recurringMaster)))
        val afterNewPull = machine.applyPull(afterStalePull, newer, startedSeq = afterStalePull.seq)
        assertEquals("Newer server", afterNewPull.visible!!.item(workKey, "evt-1")!!.summary)
    }

    @Test
    fun collectionRefreshOlderThanConfirmedWriteIsIgnoredAndNewerRefreshApplies() {
        val base = baseSnapshot()
        val begun = machine.begin(
            machine.start(base),
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Optimistic", existingUid = "evt-1")),
        )
        val writeStartedSeq = begun.state.collectionSeq[workKey] ?: 0L
        val confirmed = machine.confirm(
            begun.state,
            begun.id,
            ServerWriteResult.Upsert(serverEvent("evt-1", "Server truth")),
        )
        val staleRefresh = machine.applyCollection(
            state = confirmed,
            calendarKey = workKey,
            startedSeq = 0L,
            items = base.items[workKey].orEmpty(),
            occurrences = base.occurrences[workKey].orEmpty(),
            syncedAt = 2_000L,
        )
        assertEquals("Server truth", staleRefresh.visible!!.item(workKey, "evt-1")!!.summary)
        assertSame(confirmed, staleRefresh)
        assertTrue(writeStartedSeq == 0L)

        val freshItems = listOf(taskTodo, serverEvent("evt-1", "Refreshed truth"), recurringMaster)
        val freshRefresh = machine.applyCollection(
            state = confirmed,
            calendarKey = workKey,
            startedSeq = confirmed.seq,
            items = freshItems,
            occurrences = base.occurrences[workKey].orEmpty(),
            syncedAt = 2_000L,
        )
        assertEquals("Refreshed truth", freshRefresh.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals(2_000L, freshRefresh.confirmed!!.lastSyncedAt)
    }

    @Test
    fun pendingOptimisticOverlaySurvivesCollectionRefresh() {
        val base = baseSnapshot()
        val begun = machine.begin(
            machine.start(base),
            WriteAction.Edit(workKey, "evt-1", eventDraft(title = "Typing locally", existingUid = "evt-1")),
        )
        val refreshed = machine.applyCollection(
            state = begun.state,
            calendarKey = workKey,
            startedSeq = begun.state.seq,
            items = base.items[workKey].orEmpty(),
            occurrences = base.occurrences[workKey].orEmpty(),
            syncedAt = 3_000L,
        )
        assertEquals("Typing locally", refreshed.visible!!.item(workKey, "evt-1")!!.summary)
        assertEquals("Design review", refreshed.confirmed!!.item(workKey, "evt-1")!!.summary)
    }
}
