package dev.calendarx.app.domain

/** Exact user-facing copy from the CalendarX Android design spec §7 (E1–E23). */
object Copy {
    // E1 / A1 Agreement day empty (XER-910)
    const val AGENDA_EMPTY_TITLE = "Nothing scheduled"
    const val AGENDA_EMPTY_BODY =
        "Events and dated reminders for this day will show up here."
    const val NEW_EVENT = "New event"

    // A2–A10 Agenda day view (XER-910)
    const val AGENDA_NO_TIMED = "No timed events"
    const val AGENDA_ANYTIME = "Anytime"
    const val AGENDA_REMINDER_TAG = "REMINDER"
    const val AGENDA_YESTERDAY = "Yesterday"
    const val AGENDA_TODAY = "Today"
    const val AGENDA_TOMORROW = "Tomorrow"
    const val DAY_NOT_LOADED_TITLE = "This day isn't loaded"
    const val DAY_NOT_LOADED_BODY =
        "CalendarX keeps the visible month and the next two weeks on this device. Pick a day in that range, or go back to today."
    const val OUTSIDE_DAY_OFFLINE_BAR = "Offline — this day isn't saved"
    const val SELECT_DATE = "Select date"

    /** A3 leftover caption: `{round(unscheduledMinutes / 60)} h unscheduled` (half-up). */
    fun agendaUnscheduledCaption(minutes: Int): String =
        "${kotlin.math.floor(minutes / 60.0 + 0.5).toInt()} h unscheduled"

    /** A4 reminder overflow row: `+{N} more`. */
    fun agendaMoreReminders(n: Int): String = "+$n more"

    /** A9 offline bar line 2: `Saved offline: {range}`. */
    fun savedOfflineRange(range: String): String = "Saved offline: $range"

    /** A9 out-of-window offline body. */
    fun outsideDayOfflineBody(range: String, date: String): String =
        "Events saved offline cover $range. Connect to load $date."

    // E2 Reminders empty
    const val TASKS_EMPTY_TITLE = "No reminders yet"
    const val TASKS_EMPTY_BODY =
        "Reminders live alongside your events. Tick one done when it's finished — dated ones also show on the calendar."
    const val NEW_TASK = "New reminder"

    // E3 Error card (read failure)
    const val ERROR_TITLE = "Can't reach your calendar"
    const val ERROR_HINT =
        "The CalDAV server didn't answer. Check the connection in Settings — events already saved on this device stay visible until the next successful sync."
    const val RETRY = "Retry"
    const val SETTINGS = "Settings"

    // E4 Error, cache cold
    const val NOTHING_LOADED_TITLE = "Nothing loaded yet"
    const val NOTHING_LOADED_BODY =
        "No events are saved on this device yet, so there is nothing to show offline."

    // E5 Offline bar
    const val OFFLINE_SHOWING_SAVED = "Offline — showing saved events"
    const val OFFLINE_RANGE_BAR = "Offline — this month isn't saved"

    // E6 Outside saved range
    const val OUTSIDE_MONTH_TITLE = "This month isn't saved on this device"
    const val OUTSIDE_WEEK_TITLE = "This week isn't saved on this device"
    const val OUTSIDE_DAY_TITLE = "This day isn't saved on this device"

    // E7 Sync row
    const val NOT_SYNCED_YET = "Not synced yet"
    const val SYNCING = "Syncing…"

    // E8 Write failure (P3 will use these; kept with the deck so copy lives in one place)
    const val SAVE_OFFLINE_TITLE = "Couldn't save — You're offline."
    const val SAVE_KEPT_BODY = "Your changes are still here. Try again when you're back online."

    /**
     * Optimistic-write failure banner: says what failed, the reason, and that the
     * optimistic change was undone (or the reminder is unchanged), matching E8's tone.
     */
    fun writeFailureBanner(verb: String, message: String?, offline: Boolean, unchanged: String): String {
        val reason = if (offline || message.isNullOrBlank()) "You're offline." else message
        return "Couldn't $verb — $reason $unchanged"
    }

    const val CHANGE_UNDONE = "Your change was undone."
    const val TASK_UNCHANGED = "The reminder is unchanged."
    const val ITEM_RESTORED = "It's still in your calendar."

    // E9 Session expired
    const val SESSION_EXPIRED = "Your session expired. Sign in again."

    // E10 Validation
    const val EVENT_TITLE_REQUIRED = "Give the event a title before saving."
    const val TASK_TITLE_REQUIRED = "Give the reminder a title before saving."
    const val VALID_DATE_REQUIRED = "Pick a valid date."

    // E12 / E13 confirmations
    const val SIGN_OUT_TITLE = "Sign out?"
    const val SIGN_OUT_BODY =
        "Signing out revokes this device's token and clears the offline copy. You'll need to sign in again."
    const val SIGN_OUT = "Sign out"
    const val SIGNING_OUT = "Signing out…"
    const val CANCEL = "Cancel"
    const val CHANGE_SERVER_TITLE = "Change server?"
    const val CHANGE_SERVER_BODY = "You'll be signed out and the offline copy cleared."
    const val CHANGE = "Change"

    // E14 Onboarding origin
    const val ORIGIN_H1 = "Connect to your CalendarX server"
    const val ORIGIN_LEAD = "CalendarX is self-hosted. Enter the address of the server you use."
    const val SERVER_URL = "Server URL"
    const val ORIGIN_FOOTNOTE =
        "The app checks GET /api/health and stores only the server address on this device."
    const val ORIGIN_CONNECT = "Connect"
    const val ORIGIN_CHECKING = "Checking server…"
    const val ORIGIN_CLEARTEXT_WARNING =
        "This server uses http:// — unencrypted HTTP. Use HTTPS unless it is your own trusted network."
    const val ORIGIN_PROBE_ERROR =
        "Couldn't reach a CalendarX server at that address. Check the URL and that the server is running (it answers GET /api/health)."

    // E15 Sign in
    const val SIGN_IN = "Sign in"
    const val SIGN_UP = "Create an account"
    const val SIGN_IN_LEAD = "Use your CalendarX account on this server."
    const val EMAIL = "Email"
    const val PASSWORD = "Password"
    const val SIGNING_IN = "Signing in…"
    const val MISSING_FIELDS = "Enter your email and password."

    // E16 Connection
    const val CONNECTION_H1 = "Connect your calendar"
    const val CONNECTION_LEAD =
        "Your CalDAV details go to your own CalendarX server and stay there — never on this device."
    const val CONNECTION_TEST = "Test connection"
    const val CONNECTION_TESTING = "Testing…"
    const val CONNECTION_SAVE = "Save & open calendar"
    const val CONNECTION_SAVED_H1 = "You're connected"
    const val CONNECTION_OPEN = "Open calendar"

    // E17 Settings
    const val SETTINGS_TITLE = "Settings"
    const val ACCOUNT = "Account"
    const val CONNECTION = "Connection"
    const val NOTIFICATIONS = "Notifications"
    const val APPEARANCE = "Appearance"
    const val ABOUT = "About"
    const val SIGN_OUT_ROW = "Sign out"
    const val ACTIVE = "Active"
    const val SERVER = "Server"
    const val HOME_CALENDAR = "Home Calendar"
    const val PUSH_NOTIFICATIONS = "Push notifications"
    const val NOTIFICATIONS_OFF = "Notifications off"
    const val NOTIFICATIONS_OFF_SUB =
        "UnifiedPush via your own server — no Google. Needs a distributor such as ntfy."
    // P4 Settings notifications row (design §4.10 / E17; mapped in ReminderStatus.copy()).
    const val NOTIFICATIONS_ON = "Notifications on this device"
    const val NOTIFICATIONS_NO_DISTRIBUTOR = "No UnifiedPush distributor found"
    const val NOTIFICATIONS_REGISTERING = "Registering…"
    const val NOTIFICATIONS_SUB =
        "UnifiedPush via your own server — no Google. Needs a distributor such as ntfy."
    const val NOTIFICATIONS_NO_DISTRIBUTOR_SUB =
        "Install a UnifiedPush distributor (for example ntfy with UnifiedPush enabled) to receive notifications."
    const val NOTIFICATIONS_BLOCKED_SUB =
        "Notifications are blocked for CalendarX — allow them in Android settings."
    const val NOTIFICATIONS_TURN_ON = "Turn on"
    const val NOTIFICATIONS_TURN_OFF = "Turn off"
    const val NOTIFICATIONS_OPEN_DISTRIBUTOR = "Open distributor settings"
    const val NOTIFICATIONS_OPEN_SETTINGS = "Open settings"
    const val SYSTEM = "System"
    const val LIGHT = "Light"
    const val DARK = "Dark"
    const val APP_NAME = "CalendarX for Android"

    // E18 Detail
    const val WHEN = "When"
    const val DUE = "Due"
    const val REPEATS = "Repeats"
    const val LOCATION = "Location"
    const val ATTENDEES = "Attendees"
    const val NOTES = "NOTES"
    const val COMPLETED = "Completed"
    const val DELETE = "Delete"
    const val CLOSE = "Close"
    const val EDIT = "Edit"
    const val UNTITLED_EVENT = "Untitled event"
    const val UNTITLED_TASK = "Untitled reminder"
    const val ITEM_GONE = "That event is no longer in this calendar."

    // E19 Editor (P3)
    const val SAVE = "Save"
    const val SAVING = "Saving…"
    const val DELETING = "Deleting…"
    const val DELETE_EVENT_TITLE = "Delete event?"
    const val DELETE_TASK_TITLE = "Delete reminder?"
    const val EDITOR_NOT_AVAILABLE = "The event editor arrives in the next update."

    // E21 Reminders
    const val TASKS = "Reminders"
    const val FILTER_TASKS = "Filter reminders"
    const val OPEN = "Open"
    const val SCHEDULED_GROUP = "Scheduled"
    const val UNDATED_GROUP = "No due date"
    const val COMPLETED_GROUP = "Completed"
    const val CANCELLED_GROUP = "Cancelled"
    const val DUE_TODAY = "Today"
    const val DUE_TOMORROW = "Tomorrow"
    const val DUE_YESTERDAY = "Yesterday"
    const val NO_DUE_DATE = "No due date"
    const val NO_DATE = NO_DUE_DATE
    const val CLEAR_FILTER = "Clear filter"

    /** Undated ("gap") reminders: how they behave, stated where they live and in Detail. */
    const val UNDATED_INFO_TITLE = "Reminders with no due date"
    const val UNDATED_INFO_BODY =
        "They stay in this list until you tick them done, and they never appear on the calendar. " +
            "If one repeats on a gap (like a chore), ticking it done starts its next cycle — its note says how often."
    const val UNDATED_DETAIL =
        "Stays in Reminders until you mark it done. It doesn't appear on the calendar."
    const val EDITOR_UNDATED_HINT =
        "No due date — this reminder stays in Reminders until you mark it done."
    const val NO_DUE_DATE_SWITCH = "No due date"

    fun remindersSubtitle(open: Int, done: Int): String =
        if (open == 0 && done == 0) "No reminders yet" else "$open open · $done done"

    // E22 Search
    const val SEARCH_PLACEHOLDER = "Search events and reminders"
    const val EVENTS = "Events"
    const val ACTIONS = "Actions"
    const val GO_TO_TODAY = "Go to today"
    const val NEW_EVENT_WITH_TITLE = "New event with this title"

    // E23 Month
    const val TODAY = "Today"
    const val OPEN_DAY = "Open day"
    const val NO_CALENDARS = "No calendars"

    // Shared
    const val ALL_DAY = "All day"
    const val BACK = "Back"
    const val CLOSE_CD = "Close"
    const val REFRESH_CD = "Refresh calendar"
    const val SEARCH_CD = "Search"
    const val SETTINGS_CD = "Settings"
    const val ZERO_COLLECTIONS_BODY =
        "No calendars were found on your CalDAV server yet. Add a collection on your server, then refresh."
}
