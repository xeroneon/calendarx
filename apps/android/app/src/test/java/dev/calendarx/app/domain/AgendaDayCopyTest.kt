package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class AgendaDayCopyTest {
    @Test
    fun a1ToA5CopyMatchesTheDeck() {
        assertEquals("Nothing scheduled", Copy.AGENDA_EMPTY_TITLE)
        assertEquals("Events and dated reminders for this day will show up here.", Copy.AGENDA_EMPTY_BODY)
        assertEquals("New event", Copy.NEW_EVENT)
        assertEquals("No timed events", Copy.AGENDA_NO_TIMED)
        assertEquals("13 h unscheduled", Copy.agendaUnscheduledCaption(750))
        assertEquals("+2 more", Copy.agendaMoreReminders(2))
        assertEquals("Anytime", Copy.AGENDA_ANYTIME)
        assertEquals("REMINDER", Copy.AGENDA_REMINDER_TAG)
    }

    @Test
    fun a7ToA10CopyMatchesTheDeck() {
        assertEquals("Yesterday", Copy.AGENDA_YESTERDAY)
        assertEquals("Today", Copy.AGENDA_TODAY)
        assertEquals("Tomorrow", Copy.AGENDA_TOMORROW)
        assertEquals("Sat 6 Feb", DayAgenda.dayDateLabel(LocalDate.of(2027, 2, 6), Locale.US))

        assertEquals("This day isn't loaded", Copy.DAY_NOT_LOADED_TITLE)
        assertEquals(
            "CalendarX keeps the visible month and the next two weeks on this device. Pick a day in that range, or go back to today.",
            Copy.DAY_NOT_LOADED_BODY,
        )
        assertEquals("Go to today", Copy.GO_TO_TODAY)

        assertEquals("Offline — this day isn't saved", Copy.OUTSIDE_DAY_OFFLINE_BAR)
        assertEquals(
            "Saved offline: Sun, Nov 29 – Sat, Jan 9",
            Copy.savedOfflineRange(Labels.savedRange(LocalDate.of(2026, 11, 29), LocalDate.of(2027, 1, 9))),
        )
        assertEquals(
            "Events saved offline cover Sun, Nov 29 – Sat, Jan 9. Connect to load Sat, Feb 6.",
            Copy.outsideDayOfflineBody(
                Labels.savedRange(LocalDate.of(2026, 11, 29), LocalDate.of(2027, 1, 9)),
                Labels.shortDate(LocalDate.of(2027, 2, 6)),
            ),
        )
        assertEquals("This day isn't saved on this device", Copy.OUTSIDE_DAY_TITLE)
        assertEquals("Retry", Copy.RETRY)
        assertEquals("Select date", Copy.SELECT_DATE)
    }
}
