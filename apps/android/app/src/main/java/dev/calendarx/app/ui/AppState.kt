package dev.calendarx.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** P0 navigation routes: origin → login → agenda. */
sealed interface AppScreen {
    data object Origin : AppScreen
    data object Login : AppScreen
    data object Agenda : AppScreen
}

/**
 * Single-Activity navigation state, shaped like Orb's `OrbBackState`: one pure state holder
 * decides every route change and the single [onBack] decision. Kept free of `android.*` so the
 * whole back table is a JVM unit test (this host has no emulator).
 *
 * Back precedence: Agenda returns false (Android's default leaves the app), Login steps back
 * to Origin (consumed), Origin returns false (leaves the app).
 */
class AppState(initial: AppScreen = AppScreen.Origin) {

    var screen by mutableStateOf(initial)
        private set

    fun onOriginVerified() {
        screen = AppScreen.Login
    }

    fun onLoggedIn() {
        screen = AppScreen.Agenda
    }

    /** Session rejected (401) or user signed out: back to Login with the saved origin. */
    fun returnToLogin() {
        screen = AppScreen.Login
    }

    /** @return true when the press was consumed by the app, false at a root screen. */
    fun onBack(): Boolean = when (screen) {
        AppScreen.Agenda -> false
        AppScreen.Login -> {
            screen = AppScreen.Origin
            true
        }
        AppScreen.Origin -> false
    }

    companion object {
        /** Cold-start route from the saved non-secret origin + encrypted session token. */
        fun initialScreen(origin: String?, sessionToken: String?): AppScreen = when {
            origin.isNullOrBlank() -> AppScreen.Origin
            sessionToken.isNullOrBlank() -> AppScreen.Login
            else -> AppScreen.Agenda
        }
    }
}
