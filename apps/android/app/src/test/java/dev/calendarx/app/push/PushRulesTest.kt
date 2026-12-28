package dev.calendarx.app.push

import dev.calendarx.app.data.api.CalendarCollectionDto
import dev.calendarx.app.data.api.CalendarItemDto
import dev.calendarx.app.data.api.CalTimeDto
import dev.calendarx.app.data.api.HmsDto
import dev.calendarx.app.data.api.OccurrenceDto
import dev.calendarx.app.data.api.YmdDto
import dev.calendarx.app.data.cache.CachedSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * P4 pure rules: distributor selection (0/1/many + saved default), Settings row
 * state machine + copy, endpoint-change detection, reminder payload + tap-intent
 * parsing, and deep-link resolution from the synced snapshot.
 */
class PushRulesTest {

    // ---- distributor-first selection (wrapper CalendarXUnifiedPushPlugin.kt:35-81) ----

    @Test
    fun zeroDistributorsReportsNoDistributor() {
        val choice = PushRules.decideDistributor(emptyList(), null)
        assertEquals(DistributorDecision.NO_DISTRIBUTOR, choice.decision)
        assertNull(choice.distributor)
        assertEquals(DistributorDecision.NO_DISTRIBUTOR, PushRules.decideDistributor(listOf("  ", ""), "saved").decision)
    }

    @Test
    fun singleDistributorIsSavedAndUsed() {
        val choice = PushRules.decideDistributor(listOf("org.ntfy.distributor"), null)
        assertEquals(DistributorDecision.USE_SINGLE, choice.decision)
        assertEquals("org.ntfy.distributor", choice.distributor)
    }

    @Test
    fun severalDistributorsUseTheSavedDefaultWhenStillInstalled() {
        val choice = PushRules.decideDistributor(
            listOf("org.ntfy.distributor", "org.updroid.distributor"),
            "org.updroid.distributor",
        )
        assertEquals(DistributorDecision.USE_SAVED, choice.decision)
        assertEquals("org.updroid.distributor", choice.distributor)
    }

    @Test
    fun severalDistributorsWithoutUsableSavedFallBackToDefaultPicker() {
        val none = PushRules.decideDistributor(listOf("a.distributor", "b.distributor"), null)
        assertEquals(DistributorDecision.TRY_DEFAULT, none.decision)
        assertNull(none.distributor)

        val uninstalled = PushRules.decideDistributor(listOf("a.distributor", "b.distributor"), "gone.distributor")
        assertEquals(DistributorDecision.TRY_DEFAULT, uninstalled.decision)
    }

    @Test
    fun duplicateDistributorEntriesCollapseToOne() {
        val choice = PushRules.decideDistributor(listOf("org.ntfy.distributor", "org.ntfy.distributor"), null)
        assertEquals(DistributorDecision.USE_SINGLE, choice.decision)
        assertEquals("org.ntfy.distributor", choice.distributor)
    }

    // ---- Settings row state machine (design §4.10 five states) ----

    @Test
    fun disabledIsOffEvenWithDistributorEndpointAndPermission() {
        val ui = PushUiState(
            local = PushLocalState(
                endpoint = "https://ntfy.example/abc",
                registeredEndpoint = "https://ntfy.example/abc",
                enabled = false,
            ),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.OFF, PushRules.status(ui))
    }

    @Test
    fun enabledWithoutDistributorNeedsADistributor() {
        val ui = PushUiState(
            local = PushLocalState(enabled = true),
            distributors = emptyList(),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.NO_DISTRIBUTOR, PushRules.status(ui))
    }

    @Test
    fun enabledWithDistributorAndDeniedPermissionIsBlocked() {
        val ui = PushUiState(
            local = PushLocalState(enabled = true, endpoint = "https://ntfy.example/abc"),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = false,
        )
        assertEquals(ReminderStatus.BLOCKED, PushRules.status(ui))
    }

    @Test
    fun enabledWithoutEndpointIsRegistering() {
        val ui = PushUiState(
            local = PushLocalState(enabled = true),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.REGISTERING, PushRules.status(ui))
    }

    @Test
    fun endpointNotYetRegisteredOnServerIsRegistering() {
        val ui = PushUiState(
            local = PushLocalState(enabled = true, endpoint = "https://ntfy.example/abc"),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.REGISTERING, PushRules.status(ui))

        val oldServer = ui.copy(
            local = ui.local.copy(registeredEndpoint = "https://ntfy.example/old"),
        )
        assertEquals(ReminderStatus.REGISTERING, PushRules.status(oldServer))

        val inFlight = ui.copy(
            local = ui.local.copy(
                endpoint = "https://ntfy.example/abc",
                registeredEndpoint = "https://ntfy.example/abc",
                registering = true,
            ),
        )
        assertEquals(ReminderStatus.REGISTERING, PushRules.status(inFlight))
    }

    @Test
    fun registeredEndpointOnServerIsOn() {
        val ui = PushUiState(
            local = PushLocalState(
                enabled = true,
                endpoint = "https://ntfy.example/abc",
                registeredEndpoint = "https://ntfy.example/abc",
            ),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.ON, PushRules.status(ui))
    }

    @Test
    fun failedRegistrationWithoutEndpointFallsBackToOff() {
        val ui = PushUiState(
            local = PushLocalState(enabled = true, failed = true, registering = false),
            distributors = listOf("org.ntfy.distributor"),
            notificationsGranted = true,
        )
        assertEquals(ReminderStatus.OFF, PushRules.status(ui))
    }

    // ---- ReminderStatus.copy() maps every branch to the design copy ----

    @Test
    fun copyForOnShowsSuccessBadgeAndTurnOff() {
        val row = ReminderStatus.ON.copy(enabled = true)
        assertEquals("Notifications on this device", row.badge)
        assertTrue(row.success)
        assertEquals("UnifiedPush via your own server — no Google. Needs a distributor such as ntfy.", row.sub)
        assertEquals(listOf(ReminderActionKind.TURN_OFF), row.actions.map { it.kind })
        assertEquals(listOf("Turn off"), row.actions.map { it.label })
    }

    @Test
    fun copyForOffShowsMutedBadgeAndTurnOn() {
        val row = ReminderStatus.OFF.copy(enabled = false)
        assertEquals("Notifications off", row.badge)
        assertFalse(row.success)
        assertEquals("UnifiedPush via your own server — no Google. Needs a distributor such as ntfy.", row.sub)
        assertEquals(listOf(ReminderActionKind.TURN_ON), row.actions.map { it.kind })
        assertEquals(listOf("Turn on"), row.actions.map { it.label })
    }

    @Test
    fun copyForNoDistributorShowsInstallInstructionsAndDistributorIntent() {
        val row = ReminderStatus.NO_DISTRIBUTOR.copy(enabled = true)
        assertEquals("No UnifiedPush distributor found", row.badge)
        assertFalse(row.success)
        assertEquals(
            "Install a UnifiedPush distributor (for example ntfy with UnifiedPush enabled) to receive notifications.",
            row.sub,
        )
        assertEquals(
            listOf(
                ReminderAction(ReminderActionKind.OPEN_DISTRIBUTOR_SETTINGS, "Open distributor settings"),
                ReminderAction(ReminderActionKind.TURN_OFF, "Turn off"),
            ),
            row.actions,
        )
        // When the reminder request was never enabled there is no Turn off action.
        assertEquals(
            listOf(ReminderActionKind.OPEN_DISTRIBUTOR_SETTINGS),
            ReminderStatus.NO_DISTRIBUTOR.copy(enabled = false).actions.map { it.kind },
        )
    }

    @Test
    fun copyForBlockedShowsBlockedSubAndSystemSettingsAction() {
        val row = ReminderStatus.BLOCKED.copy(enabled = true)
        assertEquals("Notifications off", row.badge)
        assertFalse(row.success)
        assertEquals("Notifications are blocked for CalendarX — allow them in Android settings.", row.sub)
        assertEquals(
            listOf(
                ReminderAction(ReminderActionKind.OPEN_NOTIFICATION_SETTINGS, "Open settings"),
                ReminderAction(ReminderActionKind.TURN_OFF, "Turn off"),
            ),
            row.actions,
        )
    }

    @Test
    fun copyForRegisteringShowsRegisteringBadge() {
        val row = ReminderStatus.REGISTERING.copy(enabled = true)
        assertEquals("Registering…", row.badge)
        assertFalse(row.success)
        assertEquals("UnifiedPush via your own server — no Google. Needs a distributor such as ntfy.", row.sub)
        assertEquals(listOf(ReminderActionKind.TURN_OFF), row.actions.map { it.kind })
    }

    // ---- endpoint-change detection ----

    @Test
    fun endpointChangeIsDetectedForRefreshAndServerRegistration() {
        assertTrue(PushRules.endpointChanged(null, "https://ntfy.example/abc"))
        assertFalse(PushRules.endpointChanged("https://ntfy.example/abc", "https://ntfy.example/abc"))
        assertTrue(PushRules.endpointChanged("https://ntfy.example/abc", "https://ntfy.example/new"))
        assertTrue(PushRules.endpointChanged("https://ntfy.example/abc", null))
        assertFalse(PushRules.endpointChanged(null, null))

        assertTrue(PushRules.shouldRegisterOnServer(null, "https://ntfy.example/abc"))
        assertTrue(PushRules.shouldRegisterOnServer("https://ntfy.example/old", "https://ntfy.example/abc"))
        assertFalse(PushRules.shouldRegisterOnServer("https://ntfy.example/abc", "https://ntfy.example/abc"))
        assertFalse(PushRules.shouldRegisterOnServer("https://ntfy.example/abc", null))
        assertFalse(PushRules.shouldRegisterOnServer(null, "   "))
    }

    // ---- payload + tap-intent parsing ----

    @Test
    fun reminderPayloadParsesSchedulerTitleBodyAndEventKey() {
        val payload = PushRules.parseReminderPayload(
            """{"title":"Design review","body":"15 minutes before · Room 2","eventKey":"evt_ab12cd"}"""
        )
        assertEquals("Design review", payload.title)
        assertEquals("15 minutes before · Room 2", payload.body)
        assertEquals("evt_ab12cd", payload.eventKey)
    }

    @Test
    fun reminderPayloadFallsBackForMissingOrMalformedFields() {
        val empty = PushRules.parseReminderPayload("{}")
        assertEquals("CalendarX", empty.title)
        assertEquals("Calendar notification", empty.body)
        assertNull(empty.eventKey)

        val blank = PushRules.parseReminderPayload("""{"title":"  ","body":"","eventKey":"   "}""")
        assertEquals("CalendarX", blank.title)
        assertEquals("Calendar notification", blank.body)
        assertNull(blank.eventKey)

        val malformed = PushRules.parseReminderPayload("not json at all")
        assertEquals("CalendarX", malformed.title)
        assertEquals("Calendar notification", malformed.body)
        assertNull(malformed.eventKey)

        val notString = PushRules.parseReminderPayload("""{"title":"Standup","eventKey":42}""")
        assertEquals("Standup", notString.title)
        assertNull(notString.eventKey)

        assertNull(PushRules.parseReminderPayload(null).eventKey)
    }

    @Test
    fun tapIntentExtraTrimsTheEventKeyAndRejectsBlank() {
        assertEquals("evt_ab12cd", PushRules.parseEventKey("  evt_ab12cd  "))
        assertNull(PushRules.parseEventKey("   "))
        assertNull(PushRules.parseEventKey(""))
        assertNull(PushRules.parseEventKey(null))
    }

    // ---- deep link from notification tap ----

    private val zone: ZoneId = ZoneId.of("America/Los_Angeles")

    private fun snapshot(
        items: Map<String, List<CalendarItemDto>>,
        occurrences: Map<String, List<OccurrenceDto>> = emptyMap(),
    ): CachedSnapshot = CachedSnapshot(
        collections = items.keys.map { CalendarCollectionDto(it, it) },
        items = items,
        occurrences = occurrences,
        windowStart = LocalDate.of(2026, 12, 15),
        windowEnd = LocalDate.of(2027, 1, 15),
        lastSyncedAt = 1_797_000_000_000L,
    )

    @Test
    fun foundEventPicksTheOccurrenceNearestNowForItsDate() {
        val item = CalendarItemDto(uid = "evt1", kind = "event", summary = "Design review")
        val snap = snapshot(
            items = mapOf("work" to listOf(item)),
            occurrences = mapOf(
                "work" to listOf(
                    OccurrenceDto("evt1", "2026-12-22T17:00:00Z", "2026-12-22T18:30:00Z", "2026-12-22T9:0", false),
                    OccurrenceDto("evt1", "2026-12-29T17:00:00Z", "2026-12-29T18:30:00Z", "2026-12-29T9:0", false),
                )
            ),
        )
        // Reminder fired 10 min before the Dec 22 occurrence (17:00Z = 09:00 PST).
        val nowMs = java.time.Instant.parse("2026-12-22T16:50:00Z").toEpochMilli()
        val resolved = PushDeepLinks.resolve(snap, "evt1", nowMs, zone)
        assertEquals(
            PushTapResolution.Found("work", "evt1", "event", LocalDate.of(2026, 12, 22)),
            resolved,
        )
    }

    @Test
    fun allDayOccurrenceUsesTheWallClockDateFromStartLocal() {
        val snap = snapshot(
            items = mapOf("home" to listOf(CalendarItemDto(uid = "evt2", kind = "event", summary = "Holiday"))),
            occurrences = mapOf(
                "home" to listOf(
                    OccurrenceDto("evt2", "2026-12-25T08:00:00Z", "2026-12-26T08:00:00Z", "2026-12-25", true),
                )
            ),
        )
        val nowMs = java.time.Instant.parse("2026-12-25T07:58:00Z").toEpochMilli()
        assertEquals(
            PushTapResolution.Found("home", "evt2", "event", LocalDate.of(2026, 12, 25)),
            PushDeepLinks.resolve(snap, "evt2", nowMs, zone),
        )
    }

    @Test
    fun taskTapResolvesItsCollectionAndDueDate() {
        val due = CalTimeDto(kind = "date", date = YmdDto(2026, 12, 23), time = HmsDto(17, 0, 0))
        val snap = snapshot(items = mapOf("home" to listOf(CalendarItemDto(uid = "task1", kind = "task", summary = "Notes", due = due))))
        assertEquals(
            PushTapResolution.Found("home", "task1", "task", LocalDate.of(2026, 12, 23)),
            PushDeepLinks.resolve(snap, "task1", 0L, zone),
        )
    }

    @Test
    fun missingItemAndBlankKeyAndNoSnapshotAreDistinguished() {
        val snap = snapshot(items = mapOf("home" to listOf(CalendarItemDto(uid = "other", kind = "event"))))
        assertEquals(PushTapResolution.Missing, PushDeepLinks.resolve(snap, "evt_missing", 0L, zone))
        assertEquals(PushTapResolution.Missing, PushDeepLinks.resolve(snap, "  ", 0L, zone))
        assertEquals(PushTapResolution.NeedData, PushDeepLinks.resolve(null, "evt1", 0L, zone))
        assertEquals(PushTapResolution.Missing, PushDeepLinks.resolve(null, null, 0L, zone))
    }
}
