package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class AgendaDayModelTest {
    private val zone = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 12, 22)

    private fun occ(
        uid: String,
        startUtc: String,
        endUtc: String,
        summary: String = uid,
        allDay: Boolean = false,
        startLocal: String = startUtc.take(10),
        location: String? = null,
    ) = AgendaOccurrence(
        uid = uid,
        calendarKey = "work",
        calendarName = "Work",
        calendarColor = "#2563eb",
        summary = summary,
        startUtc = startUtc,
        endUtc = endUtc,
        startLocal = startLocal,
        allDay = allDay,
        location = location,
    )

    private fun task(
        uid: String,
        summary: String,
        dueTime: String? = null,
        dueDate: LocalDate? = date,
        status: String? = null,
    ) = TaskItem(
        uid = uid,
        calendarKey = "reminders",
        calendarName = "Reminders",
        calendarColor = null,
        summary = summary,
        status = status,
        dueDate = dueDate,
        dueTime = dueTime,
    )

    @Test
    fun crossMidnightIsClampedToTheViewedDay() {
        val d = DayAgenda.build(
            listOf(occ("dinner", "2026-12-22T22:00:00Z", "2026-12-23T02:00:00Z", summary = "Dinner with team")),
            emptyList(),
            date,
            zone,
        )
        val block = d.blocks.single()
        assertEquals(1320, block.startMin)
        assertEquals(1440, block.endMin)
        assertEquals(120, block.durationMin)
        assertFalse(block.startsBeforeDay)
        assertTrue(block.continuesAfterDay)
        assertEquals("22:00–24:00", DayAgenda.formatTimeLabel(block.startMin, block.endMin, is24 = true))
        assertEquals("Dinner with team", block.title)
    }

    @Test
    fun sameDayEventHasNoContinuationFlags() {
        val d = DayAgenda.build(
            listOf(occ("e", "2026-12-22T23:00:00Z", "2026-12-22T23:45:00Z", summary = "Late")),
            emptyList(),
            date,
            zone,
        )
        val block = d.blocks.single()
        assertEquals(1380, block.startMin)
        assertEquals(1425, block.endMin)
        assertFalse(block.startsBeforeDay)
        assertFalse(block.continuesAfterDay)
    }

    @Test
    fun wholeDayTimedSpanIsLiftedToAllDay() {
        val d = DayAgenda.build(
            listOf(
                occ("whole", "2026-12-22T00:00:00Z", "2026-12-23T00:00:00Z", summary = "Offsite"),
                // 20:00 the day before → 03:00 the day after: covers the whole viewed day.
                occ("span", "2026-12-21T20:00:00Z", "2026-12-23T03:00:00Z", summary = "Trip"),
            ),
            emptyList(),
            date,
            zone,
        )
        assertTrue(d.blocks.isEmpty())
        assertEquals(2, d.allDay.size)
        assertTrue(d.allDay.all { it.lifted })
        assertEquals(setOf("Offsite", "Trip"), d.allDay.map { it.title }.toSet())
    }

    @Test
    fun allDayOccurrenceGoesToTheStrip() {
        val d = DayAgenda.build(
            listOf(
                occ(
                    "sprint",
                    "2026-12-22T00:00:00Z",
                    "2026-12-23T00:00:00Z",
                    summary = "Sprint 24 ends",
                    allDay = true,
                    startLocal = "2026-12-22",
                ),
            ),
            emptyList(),
            date,
            zone,
        )
        assertEquals(listOf("Sprint 24 ends"), d.allDay.map { it.title })
        assertFalse(d.allDay.single().lifted)
        assertTrue(d.blocks.isEmpty())
    }

    @Test
    fun blockOrderPrefersStartThenLongerThenTitleThenId() {
        val d = DayAgenda.build(
            listOf(
                occ("b", "2026-12-22T10:00:00Z", "2026-12-22T11:00:00Z", summary = "Beta"),
                occ("a", "2026-12-22T10:00:00Z", "2026-12-22T12:00:00Z", summary = "Alpha"),
                occ("c", "2026-12-22T10:00:00Z", "2026-12-22T11:00:00Z", summary = "Alpha"),
                occ("earlier", "2026-12-22T09:00:00Z", "2026-12-22T09:30:00Z", summary = "Zeta"),
            ),
            emptyList(),
            date,
            zone,
        )
        // Start asc; tie → longer first; tie → title; tie → id.
        assertEquals(listOf("Zeta", "Alpha", "Alpha", "Beta"), d.blocks.map { it.title })
        assertEquals(listOf("a", "c", "b"), d.blocks.drop(1).map { it.uid })
    }

    @Test
    fun remindersOrderOpenTimedThenOpenUntimedThenCompleted() {
        val d = DayAgenda.build(
            emptyList(),
            listOf(
                task("t1", "Book flights", dueTime = "14:00"),
                task("t2", "Renew parking pass", dueTime = "09:00", status = "COMPLETED"),
                task("t3", "Zeta call"),
                task("t4", "Alpha call"),
                task("t5", "Morning standup", dueTime = "08:30"),
                task("t6", "Cancel me", status = "CANCELLED"),
                task("t7", "Elapsed", dueTime = "10:00", status = "COMPLETED"),
            ),
            date,
            zone,
        )
        assertEquals(
            listOf("Morning standup", "Book flights", "Alpha call", "Zeta call", "Elapsed", "Renew parking pass"),
            d.reminders.map { it.title },
        )
        assertEquals(4, d.reminderOverflow)
        assertTrue(d.blocks.isEmpty())
    }

    @Test
    fun reminderOverflowReflectsRowsBeyondTwo() {
        val d3 = DayAgenda.build(
            emptyList(),
            listOf(task("1", "A"), task("2", "B"), task("3", "C")),
            date,
            zone,
        )
        assertEquals(1, d3.reminderOverflow)
        val d2 = DayAgenda.build(emptyList(), listOf(task("1", "A"), task("2", "B")), date, zone)
        assertEquals(0, d2.reminderOverflow)
    }

    @Test
    fun timedReminderNeverBecomesATimelineBlock() {
        val d = DayAgenda.build(
            emptyList(),
            listOf(task("t", "Call", dueTime = "09:00")),
            date,
            zone,
        )
        assertTrue(d.blocks.isEmpty())
        assertEquals(540, d.reminders.single().dueMinute)
    }

    @Test
    fun twelveHourAndTierOneTimeLabels() {
        // 12 h same half-day keeps the suffix once; spanning AM/PM repeats it.
        assertEquals("9:30 – 11:00 AM", DayAgenda.formatTimeLabel(570, 660, is24 = false, locale = Locale.US))
        assertEquals("11:30 AM – 1:00 PM", DayAgenda.formatTimeLabel(690, 780, is24 = false, locale = Locale.US))
        assertEquals("09:00–10:30", DayAgenda.formatTimeLabel(540, 630, is24 = true, locale = Locale.US))
        // Tier one falls back to the start alone when the 12 h range exceeds 11 chars.
        assertEquals("9:30 AM", DayAgenda.tierOneTimeLabel(570, 660, is24 = false, locale = Locale.US))
        assertEquals("09:00–10:30", DayAgenda.tierOneTimeLabel(540, 630, is24 = true, locale = Locale.US))
    }

    @Test
    fun secondaryLineAndA11yLabel() {
        val d = DayAgenda.build(
            listOf(
                occ(
                    "dinner",
                    "2026-12-22T22:00:00Z",
                    "2026-12-23T02:00:00Z",
                    summary = "Dinner with team",
                    location = "Room 2 · Work",
                ),
            ),
            emptyList(),
            date,
            zone,
        )
        val block = d.blocks.single()
        assertEquals("Continues tomorrow", DayAgenda.secondaryText(block))
        assertEquals(
            "Dinner with team, 10:00 PM to midnight, Room 2 · Work, Continues tomorrow. Event",
            DayAgenda.blockA11yLabel(block, is24 = false, locale = Locale.US),
        )
    }

    @Test
    fun outOfDayOccurrencesAreSkipped() {
        val d = DayAgenda.build(
            listOf(
                occ("yest", "2026-12-21T09:00:00Z", "2026-12-21T10:00:00Z"),
                occ("tom", "2026-12-23T09:00:00Z", "2026-12-23T10:00:00Z"),
            ),
            emptyList(),
            date,
            zone,
        )
        assertTrue(d.isCompletelyEmpty)
    }
}
