package dev.calendarx.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.calendarx.app.domain.EditorTarget
import java.time.LocalDate

enum class Tab(val label: String) {
    AGENDA("Agenda"),
    MONTH("Month"),
    WEEK("Week"),
    TASKS("Reminders"),
}

/** Detail sheet is transient state on the hosting tab, not a route (design §3.1). */
data class ItemDetailTarget(
    val calendarKey: String,
    val uid: String,
    val date: LocalDate? = null,
)

sealed interface AppScreen {
    data object Origin : AppScreen
    data object Login : AppScreen
    data class Connection(val fromSettings: Boolean = false) : AppScreen
    data class Tabs(val tab: Tab = Tab.AGENDA, val anchor: LocalDate) : AppScreen
    data class Day(val date: LocalDate) : AppScreen
    data object Search : AppScreen
    data object Settings : AppScreen
    data class Editor(val target: EditorTarget) : AppScreen
}

/**
 * Single-Activity navigation state, shaped like Orb's `OrbBackState`: one pure state holder
 * decides every route change and the single [onBack] decision (design §3.1 back table).
 * Free of `android.*` so the navigation table is a JVM unit test.
 */
class AppState(
    initial: AppScreen = AppScreen.Origin,
    private val today: LocalDate = LocalDate.now(),
) {
    var screen by mutableStateOf(initial)
        private set
    var detail by mutableStateOf<ItemDetailTarget?>(null)
        private set

    private val backStack = mutableListOf<AppScreen>()

    /** The screen under the current route (the host the editor was pushed from, §13.1). */
    val screenBehind: AppScreen?
        get() = backStack.lastOrNull()

    fun onOriginVerified() {
        clearStack()
        screen = AppScreen.Login
    }

    fun onLoggedIn(hasConnection: Boolean, today: LocalDate = this.today) {
        clearStack()
        screen = if (hasConnection) AppScreen.Tabs(Tab.AGENDA, today)
        else AppScreen.Connection(fromSettings = false)
    }

    fun goToTabs(tab: Tab, anchor: LocalDate) {
        clearStack()
        detail = null
        screen = AppScreen.Tabs(tab, anchor)
    }

    fun selectTab(tab: Tab) {
        detail = null
        when (val current = screen) {
            is AppScreen.Tabs -> screen = current.copy(tab = tab)
            is AppScreen.Day -> {
                clearStack()
                screen = AppScreen.Tabs(tab, current.date)
            }
            else -> Unit
        }
    }

    /** Month/Week navigation moves the shared anchor date without pushing a route. */
    fun setAnchor(anchor: LocalDate) {
        val current = screen as? AppScreen.Tabs ?: return
        screen = current.copy(anchor = anchor)
    }

    fun openDay(date: LocalDate) {
        detail = null
        if (screen is AppScreen.Day) {
            screen = AppScreen.Day(date)
        } else {
            push(AppScreen.Day(date))
        }
    }

    /**
     * Month day tap: land on the main Agenda tab for the tapped day instead of the
     * pushed Day screen, whose bottom bar is owned by the Week tab.
     */
    fun openAgendaDay(date: LocalDate) {
        goToTabs(Tab.AGENDA, date)
    }

    fun openSearch() {
        if (screen is AppScreen.Tabs) {
            detail = null
            push(AppScreen.Search)
        }
    }

    fun openSettings() {
        detail = null
        push(AppScreen.Settings)
    }

    fun openConnection(fromSettings: Boolean) {
        detail = null
        push(AppScreen.Connection(fromSettings))
    }

    fun onConnectionSaved(anchor: LocalDate) {
        val current = screen as? AppScreen.Connection
        clearStack()
        screen = if (current?.fromSettings == true) AppScreen.Settings
        else AppScreen.Tabs(Tab.AGENDA, anchor)
    }

    fun openDetail(target: ItemDetailTarget) {
        detail = target
    }

    /** Full-screen editor route (design §3.1): detail closes first, editor is pushed. */
    fun openEditor(target: EditorTarget) {
        detail = null
        if (screen is AppScreen.Editor) screen = AppScreen.Editor(target) else push(AppScreen.Editor(target))
    }

    /** Successful save/delete: pop the editor back to its host screen (idempotent, §13.1). */
    fun closeEditor() {
        if (screen is AppScreen.Editor) popOr(AppScreen.Tabs(Tab.AGENDA, today))
    }

    fun closeDetail() {
        detail = null
    }

    /** Session rejected (401) or user signed out: back to Login with the saved origin. */
    fun returnToLogin() {
        clearStack()
        detail = null
        screen = AppScreen.Login
    }

    fun switchServer() {
        clearStack()
        detail = null
        screen = AppScreen.Origin
    }

    /** Search result / notification jump: switch host tab and anchor, then open the detail. */
    fun openItem(tab: Tab, date: LocalDate?, target: ItemDetailTarget) {
        clearStack()
        screen = AppScreen.Tabs(tab, date ?: today)
        detail = target
    }

    /** @return true when the press was consumed by the app, false at a root screen. */
    fun onBack(): Boolean {
        if (detail != null) {
            detail = null
            return true
        }
        return when (val current = screen) {
            AppScreen.Origin -> false
            AppScreen.Login -> {
                screen = AppScreen.Origin
                true
            }
            is AppScreen.Tabs -> {
                if (current.tab == Tab.AGENDA) {
                    false
                } else {
                    screen = current.copy(tab = Tab.AGENDA)
                    true
                }
            }
            is AppScreen.Day -> {
                popOr(AppScreen.Tabs(Tab.WEEK, current.date))
                true
            }
            is AppScreen.Connection -> {
                screen = if (current.fromSettings) AppScreen.Settings else AppScreen.Login
                true
            }
            AppScreen.Search -> {
                popOr(AppScreen.Tabs(Tab.AGENDA, today))
                true
            }
            AppScreen.Settings -> {
                popOr(AppScreen.Tabs(Tab.AGENDA, today))
                true
            }
            is AppScreen.Editor -> {
                popOr(AppScreen.Tabs(Tab.AGENDA, today))
                true
            }
        }
    }

    private fun push(next: AppScreen) {
        backStack += screen
        screen = next
    }

    private fun popOr(fallback: AppScreen) {
        screen = if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex) else fallback
    }

    private fun clearStack() {
        backStack.clear()
    }

    companion object {
        /** Cold-start route from the saved non-secret origin + encrypted device token. */
        fun initialScreen(
            origin: String?,
            token: String?,
            today: LocalDate = LocalDate.now(),
        ): AppScreen = when {
            origin.isNullOrBlank() -> AppScreen.Origin
            token.isNullOrBlank() -> AppScreen.Login
            else -> AppScreen.Tabs(Tab.AGENDA, today)
        }
    }
}
