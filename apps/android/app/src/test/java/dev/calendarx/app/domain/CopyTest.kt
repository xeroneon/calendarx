package dev.calendarx.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CopyTest {
    @Test
    fun emptyStatesMatchTheCopyDeck() {
        assertEquals("Nothing scheduled", Copy.AGENDA_EMPTY_TITLE)
        assertEquals(
            "Events and dated reminders for this day will show up here.",
            Copy.AGENDA_EMPTY_BODY,
        )
        assertEquals("New event", Copy.NEW_EVENT)
        assertEquals("No reminders yet", Copy.TASKS_EMPTY_TITLE)
        assertEquals(
            "Reminders live alongside your events. Tick one done when it's finished — dated ones also show on the calendar.",
            Copy.TASKS_EMPTY_BODY,
        )
        assertEquals("New reminder", Copy.NEW_TASK)
        assertEquals("Reminders", Copy.TASKS)
        assertEquals("Delete reminder?", Copy.DELETE_TASK_TITLE)
        assertEquals("Give the reminder a title before saving.", Copy.TASK_TITLE_REQUIRED)
        assertEquals("The reminder is unchanged.", Copy.TASK_UNCHANGED)
    }

    @Test
    fun errorAndOfflineStatesMatchTheCopyDeck() {
        assertEquals("Can't reach your calendar", Copy.ERROR_TITLE)
        assertEquals(
            "The CalDAV server didn't answer. Check the connection in Settings — events already saved on this device stay visible until the next successful sync.",
            Copy.ERROR_HINT,
        )
        assertEquals("Retry", Copy.RETRY)
        assertEquals("Settings", Copy.SETTINGS)
        assertEquals("Nothing loaded yet", Copy.NOTHING_LOADED_TITLE)
        assertEquals(
            "No events are saved on this device yet, so there is nothing to show offline.",
            Copy.NOTHING_LOADED_BODY,
        )
        assertEquals("Offline — showing saved events", Copy.OFFLINE_SHOWING_SAVED)
        assertEquals("Offline — this month isn't saved", Copy.OFFLINE_RANGE_BAR)
        assertEquals("This month isn't saved on this device", Copy.OUTSIDE_MONTH_TITLE)
        assertEquals("This week isn't saved on this device", Copy.OUTSIDE_WEEK_TITLE)
        assertEquals("This day isn't saved on this device", Copy.OUTSIDE_DAY_TITLE)
        assertEquals("Not synced yet", Copy.NOT_SYNCED_YET)
        assertEquals("Syncing…", Copy.SYNCING)
        assertEquals("Your session expired. Sign in again.", Copy.SESSION_EXPIRED)
    }

    @Test
    fun onboardingAndSettingsCopyMatchTheDeck() {
        assertEquals("Connect to your CalendarX server", Copy.ORIGIN_H1)
        assertEquals(
            "CalendarX is self-hosted. Enter the address of the server you use.",
            Copy.ORIGIN_LEAD,
        )
        assertEquals("Server URL", Copy.SERVER_URL)
        assertEquals(
            "The app checks GET /api/health and stores only the server address on this device.",
            Copy.ORIGIN_FOOTNOTE,
        )
        assertEquals(
            "This server uses http:// — unencrypted HTTP. Use HTTPS unless it is your own trusted network.",
            Copy.ORIGIN_CLEARTEXT_WARNING,
        )
        assertEquals(
            "Couldn't reach a CalendarX server at that address. Check the URL and that the server is running (it answers GET /api/health).",
            Copy.ORIGIN_PROBE_ERROR,
        )
        assertEquals("Sign in", Copy.SIGN_IN)
        assertEquals("Create an account", Copy.SIGN_UP)
        assertEquals("Use your CalendarX account on this server.", Copy.SIGN_IN_LEAD)
        assertEquals("Enter your email and password.", Copy.MISSING_FIELDS)
        assertEquals(
            "Signing out revokes this device's token and clears the offline copy. You'll need to sign in again.",
            Copy.SIGN_OUT_BODY,
        )
        assertEquals("You'll be signed out and the offline copy cleared.", Copy.CHANGE_SERVER_BODY)
        assertEquals("CalendarX for Android", Copy.APP_NAME)
        assertEquals("Notifications", Copy.NOTIFICATIONS)
        assertEquals("Notifications off", Copy.NOTIFICATIONS_OFF)
        assertEquals("Notifications on this device", Copy.NOTIFICATIONS_ON)
        assertEquals("No UnifiedPush distributor found", Copy.NOTIFICATIONS_NO_DISTRIBUTOR)
        assertEquals(
            "Install a UnifiedPush distributor (for example ntfy with UnifiedPush enabled) to receive notifications.",
            Copy.NOTIFICATIONS_NO_DISTRIBUTOR_SUB,
        )
        assertEquals(
            "UnifiedPush via your own server — no Google. Needs a distributor such as ntfy.",
            Copy.NOTIFICATIONS_OFF_SUB,
        )
    }

    @Test
    fun detailTasksAndNavigationCopyMatchTheDeck() {
        assertEquals("When", Copy.WHEN)
        assertEquals("Due", Copy.DUE)
        assertEquals("Repeats", Copy.REPEATS)
        assertEquals("Location", Copy.LOCATION)
        assertEquals("Attendees", Copy.ATTENDEES)
        assertEquals("NOTES", Copy.NOTES)
        assertEquals("Completed", Copy.COMPLETED)
        assertEquals("Untitled event", Copy.UNTITLED_EVENT)
        assertEquals("Untitled reminder", Copy.UNTITLED_TASK)
        assertEquals("That event is no longer in this calendar.", Copy.ITEM_GONE)
        assertEquals("Filter reminders", Copy.FILTER_TASKS)
        assertEquals("No due date", Copy.NO_DATE)
        assertEquals("Clear filter", Copy.CLEAR_FILTER)
        assertEquals("Search events and reminders", Copy.SEARCH_PLACEHOLDER)
        assertEquals("Go to today", Copy.GO_TO_TODAY)
        assertEquals("Today", Copy.TODAY)
        assertEquals("Open day", Copy.OPEN_DAY)
        assertEquals("No calendars", Copy.NO_CALENDARS)
        assertEquals(
            "No calendars were found on your CalDAV server yet. Add a collection on your server, then refresh.",
            Copy.ZERO_COLLECTIONS_BODY,
        )
    }
}
