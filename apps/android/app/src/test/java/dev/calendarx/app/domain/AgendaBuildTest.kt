package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AgendaBuildTest {
    private val la = ZoneId.of("America/Los_Angeles")
    private val today = LocalDate.of(2026, 12, 22)

    private fun occ(
        uid: String,
        summary: String,
        startUtc: String,
        endUtc: String = startUtc,
        startLocal: String = startUtc,
        allDay: Boolean = false,
    ) = AgendaOccurrence(
        uid = uid,
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = "#1A73E8",
        summary = summary,
        startUtc = startUtc,
        endUtc = endUtc,
        startLocal = startLocal,
        allDay = allDay,
    )

    private fun task(
        uid: String,
        summary: String,
        due: LocalDate? = null,
        status: String? = null,
    ) = TaskItem(
        uid = uid,
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = "#1A73E8",
        summary = summary,
        status = status,
        dueDate = due,
    )

    @Test
    fun buildsFourteenDayWindowWithEventsAndDatedTasksChronologically() {
        val occurrences = listOf(
            occ("all-day", "Holiday", "2026-12-22T08:00:00Z", "2026-12-23T08:00:00Z", "2026-12-22", allDay = true),
            occ("evening", "Dinner", "2026-12-23T03:00:00Z", "2026-12-23T04:00:00Z", "2026-12-22T19:0"),
            occ("outside", "Too far", "2027-01-10T17:00:00Z", "2027-01-10T18:00:00Z", "2027-01-10T9:0"),
        )
        val tasks = listOf(
            task("t-today", "Pay invoice", today),
            task("t-undated", "Someday", null),
            task("t-tmr", "Book flight", today.plusDays(1)),
            task("t-late", "Out of window task", today.plusDays(20)),
        )
        val agenda = Agenda.buildAgenda(occurrences, tasks, la, today)
        assertEquals(listOf("2026-12-22", "2026-12-23"), agenda.sections.map { it.date })
        assertEquals("Today", agenda.sections[0].label)
        assertEquals("Tomorrow", agenda.sections[1].label)
        // All-day first, then timed event, then the dated task (events before tasks at same day).
        assertEquals(listOf("Holiday", "Dinner", "Pay invoice"), agenda.sections[0].rows.map { it.summary })
        assertTrue(agenda.sections[0].rows[0].allDay)
        assertEquals("task", agenda.sections[0].rows[2].kind)
        assertEquals("tomorrow", agenda.sections[1].label.lowercase())
        assertEquals(listOf("Book flight"), agenda.sections[1].rows.map { it.summary })
        // Undated task trails; out-of-window rows never appear.
        assertEquals(listOf("Someday"), agenda.undated.map { it.summary })
        assertEquals(4, agenda.total)
        assertFalse(agenda.sections.flatMap { it.rows }.any { it.summary == "Too far" || it.summary == "Out of window task" })
    }

    @Test
    fun completedTasksCarryDoneStateIntoAgendaRows() {
        val agenda = Agenda.buildAgenda(
            occurrences = emptyList(),
            tasks = listOf(task("c", "Done thing", today, status = "COMPLETED")),
            zone = la,
            today = today,
        )
        val row = agenda.sections.single().rows.single()
        assertTrue(row.completed)
        assertEquals("task", row.kind)
    }

    @Test
    fun eventSortsBeforeTaskAtSameStartDayAndAllDayFirst() {
        val occurrences = listOf(
            occ("late", "Late event", "2026-12-22T20:00:00Z", "2026-12-22T21:00:00Z", "2026-12-22T12:0"),
            occ("early", "Early event", "2026-12-22T17:00:00Z", "2026-12-22T18:00:00Z", "2026-12-22T9:0"),
            occ("allday", "All day", "2026-12-22T08:00:00Z", "2026-12-23T08:00:00Z", "2026-12-22", allDay = true),
        )
        val tasks = listOf(task("task1", "Task one", today))
        val rows = Agenda.buildAgenda(occurrences, tasks, la, today).sections.single().rows
        assertEquals(listOf("All day", "Early event", "Late event", "Task one"), rows.map { it.summary })
    }

    @Test
    fun emptyInputsProduceEmptyAgendaWithNoSections() {
        val agenda = Agenda.buildAgenda(emptyList(), emptyList(), la, today)
        assertTrue(agenda.sections.isEmpty())
        assertTrue(agenda.undated.isEmpty())
        assertEquals(0, agenda.total)
    }
}

class TaskOrderTest {
    private val today = LocalDate.of(2026, 12, 22)

    private fun task(
        uid: String,
        summary: String,
        due: LocalDate? = null,
        time: String? = null,
        status: String? = null,
        percent: Int? = null,
    ) = TaskItem(
        uid = uid,
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = null,
        summary = summary,
        status = status,
        dueDate = due,
        dueTime = time,
        percentComplete = percent,
    )

    @Test
    fun openDatedFirstThenUndatedThenCompletedThenCancelled() {
        val tasks = listOf(
            task("cancelled", "Cancelled", today, status = "CANCELLED"),
            task("completed", "Completed", today, status = "COMPLETED"),
            task("undated", "Undated"),
            task("later", "Later", today.plusDays(2)),
            task("today", "Today task", today),
            task("earlier", "Earlier", today.minusDays(1)),
        )
        val sorted = TaskOrder.sortTasks(tasks)
        assertEquals(
            listOf("Earlier", "Today task", "Later", "Undated", "Completed", "Cancelled"),
            sorted.map { it.summary },
        )
    }

    @Test
    fun filterIsCaseInsensitiveSubstringAndKeepsCompleted() {
        val tasks = listOf(
            task("1", "Send Q1 Invoice", today),
            task("2", "Buy milk"),
            task("3", "INVOICE archive", today, status = "COMPLETED"),
        )
        val result = TaskOrder.filterTasks(tasks, "  invoice ")
        assertEquals(listOf("Send Q1 Invoice", "INVOICE archive"), result.map { it.summary })
        assertEquals(3, TaskOrder.filterTasks(tasks, "").size)
        assertTrue(TaskOrder.filterTasks(tasks, "zzz").isEmpty())
    }

    @Test
    fun dueLabelsAndOverdueState() {
        assertEquals("Today", Agenda.taskDueLabel(task("1", "a", today), today))
        assertEquals("Tomorrow", Agenda.taskDueLabel(task("2", "b", today.plusDays(1)), today))
        assertEquals("Yesterday", Agenda.taskDueLabel(task("3", "c", today.minusDays(1)), today))
        assertEquals("No due date", Agenda.taskDueLabel(task("4", "d", null), today))
        assertEquals("Dec 30", Agenda.taskDueLabel(task("5", "e", LocalDate.of(2026, 12, 30)), today))
        assertTrue(Agenda.isTaskOverdue(task("6", "f", today.minusDays(1)), today))
        assertFalse(Agenda.isTaskOverdue(task("7", "g", today), today))
        assertFalse(Agenda.isTaskOverdue(task("8", "h", today.minusDays(1), status = "COMPLETED"), today))
    }

    @Test
    fun openAndCompletedGroupsPartitionSortedTasks() {
        val tasks = listOf(
            task("1", "Open A", today),
            task("2", "Done B", today, status = "COMPLETED"),
            task("3", "Open C"),
        )
        assertEquals(listOf("Open A", "Open C"), TaskOrder.openTasks(tasks).map { it.summary })
        assertEquals(listOf("Done B"), TaskOrder.completedTasks(tasks).map { it.summary })
    }

    @Test
    fun reminderGroupsSplitScheduledUndatedCompletedAndCancelled() {
        val tasks = listOf(
            task("1", "Scheduled early", today),
            task("2", "Done B", today, status = "COMPLETED"),
            task("3", "No date A"),
            task("4", "Cancelled C", today, status = "CANCELLED"),
            task("5", "No date B"),
            task("6", "Scheduled later", today.plusDays(2)),
        )
        val groups = TaskOrder.groupReminders(tasks)
        assertEquals(listOf("Scheduled early", "Scheduled later"), groups.scheduled.map { it.summary })
        assertEquals(listOf("No date A", "No date B"), groups.undated.map { it.summary })
        assertEquals(listOf("Done B"), groups.completed.map { it.summary })
        assertEquals(listOf("Cancelled C"), groups.cancelled.map { it.summary })
        assertEquals(4, groups.openCount)
        assertEquals(6, groups.total)
        assertFalse(groups.isEmpty)

        val filtered = TaskOrder.filterGroups(groups, "no date b")
        assertEquals(listOf("No date B"), filtered.undated.map { it.summary })
        assertTrue(filtered.scheduled.isEmpty())
        assertTrue(filtered.completed.isEmpty())
    }

    @Test
    fun notePreviewReturnsFirstNonBlankLineAndIgnoresBlanks() {
        assertEquals(
            "Repeating chore - no fixed date. Roughly every 2 weeks.",
            TaskOrder.notePreview("  \nRepeating chore - no fixed date. Roughly every 2 weeks.\nSay done in chat"),
        )
        assertNull(TaskOrder.notePreview("   \n  "))
        assertNull(TaskOrder.notePreview(null))
    }

    @Test
    fun repeatInfoParsesCadenceFromGapNotes() {
        assertEquals(
            RepeatInfo(chip = "Repeats every 2 weeks", detail = "Every 2 weeks"),
            TaskOrder.repeatInfo(
                "Repeating chore - no fixed date. Roughly every 2 weeks. Say \"done with the espresso\" in chat",
            ),
        )
        assertEquals(
            RepeatInfo(chip = "Repeats every 3–4 weeks", detail = "Every 3–4 weeks"),
            TaskOrder.repeatInfo("Repeating chore - no fixed date. Roughly every 3-4 weeks."),
        )
        assertEquals(
            RepeatInfo(chip = "Repeats every week", detail = "Every week"),
            TaskOrder.repeatInfo("Weekly"),
        )
        assertEquals(
            RepeatInfo(chip = "Repeats", detail = "Repeats"),
            TaskOrder.repeatInfo("Repeating chore"),
        )
        assertNull(TaskOrder.repeatInfo("Buy milk"))
        assertNull(TaskOrder.repeatInfo(null))
    }

    @Test
    fun labelsFormatMonthWeekAndDates() {
        assertEquals("December 2026", Labels.monthTitle(java.time.YearMonth.of(2026, 12)))
        assertEquals("Dec 20 – 26", Labels.weekRange(LocalDate.of(2026, 12, 20)))
        assertEquals("Dec 27 – Jan 2", Labels.weekRange(LocalDate.of(2026, 12, 27)))
        assertEquals("Tue, Dec 22", Labels.shortDate(LocalDate.of(2026, 12, 22)))
        assertEquals("Tuesday, December 22", Labels.longDate(LocalDate.of(2026, 12, 22)))
        assertEquals("Sun, Nov 29 – Sat, Jan 9", Labels.savedRange(LocalDate.of(2026, 11, 29), LocalDate.of(2027, 1, 9)))
    }
}
