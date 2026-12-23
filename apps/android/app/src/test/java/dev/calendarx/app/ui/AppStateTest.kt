package dev.calendarx.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStateTest {

    @Test
    fun startsAtOriginByDefault() {
        val state = AppState()
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun happyPathMovesOriginToLoginToAgenda() {
        val state = AppState()
        state.onOriginVerified()
        assertEquals(AppScreen.Login, state.screen)
        state.onLoggedIn()
        assertEquals(AppScreen.Agenda, state.screen)
    }

    @Test
    fun backFromLoginReturnsToOriginAndIsConsumed() {
        val state = AppState(AppScreen.Login)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun backAtOriginIsNotConsumed() {
        val state = AppState(AppScreen.Origin)
        assertFalse(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun backAtAgendaIsNotConsumedSoAndroidLeavesTheApp() {
        val state = AppState(AppScreen.Agenda)
        assertFalse(state.onBack())
        assertEquals(AppScreen.Agenda, state.screen)
    }

    @Test
    fun returnToLoginFromAgendaOnSignOutOrExpiredSession() {
        val state = AppState(AppScreen.Agenda)
        state.returnToLogin()
        assertEquals(AppScreen.Login, state.screen)
        assertTrue(state.onBack())
        assertEquals(AppScreen.Origin, state.screen)
    }

    @Test
    fun initialScreenUsesSavedOriginAndToken() {
        assertEquals(AppScreen.Origin, AppState.initialScreen(null, null))
        assertEquals(AppScreen.Origin, AppState.initialScreen("", "token"))
        assertEquals(AppScreen.Origin, AppState.initialScreen(null, "token"))
        assertEquals(AppScreen.Login, AppState.initialScreen("https://calendar.example.com", null))
        assertEquals(AppScreen.Login, AppState.initialScreen("https://calendar.example.com", ""))
        assertEquals(AppScreen.Agenda, AppState.initialScreen("https://calendar.example.com", "token"))
    }
}
