package dev.calendarx.app.ui

import dev.calendarx.app.domain.EditorTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AppStateTest {

    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun tabLabelsNameTheRemindersTab() {
        assertEquals(
            listOf("Agenda", "Month", "Week", "Reminders"),
            Tab.entries.map { it.label },
        )
    }

    @Test
    fun startsAtOriginByDefault() {
        val state = AppState(AppScreen.Origin, today)
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun happyPathMovesOriginToLoginToTabsOrConnection() {
        val state = AppState(AppScreen.Origin, today)
        state.onOriginVerified()
        assertEquals(AppScreen.Login, state.screen)
        state.onLoggedIn(hasConnection = false, today = today)
        assertEquals(AppScreen.Connection(fromSettings = false), state.screen)
        state.onConnectionSaved(today)
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screen)

        val connected = AppState(AppScreen.Origin, today)
        connected.onOriginVerified()
        connected.onLoggedIn(hasConnection = true, today = today)
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), connected.screen)
    }

    @Test
    fun backFromLoginReturnsToOriginAndIsConsumed() {
        val state = AppState(AppScreen.Login, today)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun backAtOriginIsNotConsumed() {
        val state = AppState(AppScreen.Origin, today)
        assertFalse(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun backAtAgendaIsNotConsumedSoAndroidLeavesTheApp() {
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        assertFalse(state.onBack())
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screen)
    }

    @Test
    fun backOnOtherTabsSwitchesToAgendaKeepingAnchor() {
        for (tab in listOf(Tab.MONTH, Tab.WEEK, Tab.TASKS)) {
            val state = AppState(AppScreen.Tabs(tab, today), today)
            assertTrue(state.onBack())
            assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screen)
        }
    }

    @Test
    fun dayIsPushedAndBackReturnsToTheOpeningTab() {
        val state = AppState(AppScreen.Tabs(Tab.WEEK, today), today)
        state.openDay(today.plusDays(1))
        assertEquals(AppScreen.Day(today.plusDays(1)), state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Tabs(Tab.WEEK, today), state.screen)
    }

    @Test
    fun dayPrevNextReplacesTheDayWithoutGrowingTheBackStack() {
        val state = AppState(AppScreen.Tabs(Tab.MONTH, today), today)
        state.openDay(today)
        state.openDay(today.plusDays(1))
        state.openDay(today.plusDays(2))
        assertEquals(AppScreen.Day(today.plusDays(2)), state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Tabs(Tab.MONTH, today), state.screen)
    }

    @Test
    fun detailSheetClosesBeforeAnyRouteBack() {
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        state.openDetail(ItemDetailTarget("work", "uid-1", today))
        assertTrue(state.onBack())
        assertNull(state.detail)
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screen)
        assertFalse(state.onBack())
    }

    @Test
    fun settingsAndSearchPopToTheirHostTab() {
        val state = AppState(AppScreen.Tabs(Tab.TASKS, today), today)
        state.openSettings()
        assertEquals(AppScreen.Settings, state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Tabs(Tab.TASKS, today), state.screen)

        state.openSearch()
        assertEquals(AppScreen.Search, state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Tabs(Tab.TASKS, today), state.screen)
    }

    @Test
    fun connectionFromSettingsPopsToSettingsAndFirstRunBackGoesToLogin() {
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        state.openSettings()
        state.openConnection(fromSettings = true)
        assertEquals(AppScreen.Connection(true), state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Settings, state.screen)

        val firstRun = AppState(AppScreen.Connection(false), today)
        assertTrue(firstRun.onBack())
        assertEquals(AppScreen.Login, firstRun.screen)
    }

    @Test
    fun returnToLoginFromTabsOnSignOutOrExpiredSession() {
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        state.returnToLogin()
        assertEquals(AppScreen.Login, state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun initialScreenUsesSavedOriginAndToken() {
        assertEquals(AppScreen.Origin, AppState.initialScreen(null, null, today))
        assertEquals(AppScreen.Origin, AppState.initialScreen("", "token", today))
        assertEquals(AppScreen.Origin, AppState.initialScreen(null, "token", today))
        assertEquals(AppScreen.Login, AppState.initialScreen("https://calendar.example.com", null, today))
        assertEquals(AppScreen.Login, AppState.initialScreen("https://calendar.example.com", "", today))
        assertEquals(
            AppScreen.Tabs(Tab.AGENDA, today),
            AppState.initialScreen("https://calendar.example.com", "token", today),
        )
    }

    @Test
    fun bottomBarOnDaySwitchesToThatTabAnchoredAtTheDay() {
        val state = AppState(AppScreen.Tabs(Tab.WEEK, today), today)
        state.openDay(today.plusDays(1))
        state.selectTab(Tab.TASKS)
        assertEquals(AppScreen.Tabs(Tab.TASKS, today.plusDays(1)), state.screen)
        assertFalse(state.onBack().not()) // root tab back is consumed only off Agenda
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today.plusDays(1)), state.screen)
    }

    @Test
    fun monthDayOpensAgendaTabAnchoredAtThatDay() {
        val state = AppState(AppScreen.Tabs(Tab.MONTH, today), today)
        val picked = LocalDate.of(2027, 1, 14)
        state.openAgendaDay(picked)
        assertEquals(AppScreen.Tabs(Tab.AGENDA, picked), state.screen)
        assertFalse(state.onBack()) // Agenda is the root tab: back leaves the app
        assertEquals(AppScreen.Tabs(Tab.AGENDA, picked), state.screen)
    }

    @Test
    fun openItemSwitchesTabMovesAnchorAndOpensDetail() {
        val state = AppState(AppScreen.Search, today)
        val date = LocalDate.of(2026, 11, 3)
        state.openItem(Tab.TASKS, date, ItemDetailTarget("work", "t1", date))
        assertEquals(AppScreen.Tabs(Tab.TASKS, date), state.screen)
        assertEquals(ItemDetailTarget("work", "t1", date), state.detail)
        assertTrue(state.onBack())
        assertNull(state.detail)
    }

    @Test
    fun screenBehindIsNullOnRootAndTheHostWhileOnEditor() {
        assertNull(AppState(AppScreen.Origin, today).screenBehind)
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        assertNull(state.screenBehind)
        state.openEditor(EditorTarget(kind = "event", date = today))
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screenBehind)
    }

    @Test
    fun openEditorFromTabsThenCloseEditorRestoresItsHost() {
        val date = LocalDate.of(2026, 12, 23)
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, date), today)
        state.openEditor(EditorTarget(kind = "event", date = date))
        assertTrue(state.screen is AppScreen.Editor)
        state.closeEditor()
        assertEquals(AppScreen.Tabs(Tab.AGENDA, date), state.screen)
        assertNull(state.screenBehind)
    }

    @Test
    fun closeEditorWhenNotOnEditorDoesNotPop() {
        val state = AppState(AppScreen.Tabs(Tab.WEEK, today), today)
        state.openDay(today)
        state.closeEditor()
        assertEquals(AppScreen.Day(today), state.screen)
        assertEquals(AppScreen.Tabs(Tab.WEEK, today), state.screenBehind)
    }

    @Test
    fun openEditorFromEditorReplacesTargetWithoutGrowingTheStack() {
        val state = AppState(AppScreen.Tabs(Tab.AGENDA, today), today)
        state.openEditor(EditorTarget(kind = "event", date = today, prefilledTitle = "First"))
        val firstTarget = (state.screen as AppScreen.Editor).target
        state.openEditor(EditorTarget(kind = "event", date = today, prefilledTitle = "Second"))
        val replacedTarget = (state.screen as AppScreen.Editor).target
        assertEquals("Second", replacedTarget.prefilledTitle)
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screenBehind)
        state.closeEditor()
        assertEquals(AppScreen.Tabs(Tab.AGENDA, today), state.screen)
        assertEquals("First", firstTarget.prefilledTitle)
    }
}
