package dev.calendarx.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.ui.AppScreen
import dev.calendarx.app.ui.AppState
import dev.calendarx.app.ui.screens.AgendaScreen
import dev.calendarx.app.ui.screens.LoginScreen
import dev.calendarx.app.ui.screens.OriginScreen
import java.time.ZoneId

/**
 * Single-Activity Compose root: origin → login → agenda, driven by the pure [AppState].
 */
@Composable
fun CalendarXApp(
    api: ApiClient,
    prefs: AppPrefs,
    tokenStore: TokenStore,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    val state = remember {
        AppState(AppState.initialScreen(prefs.origin(), tokenStore.readToken()))
    }
    var loginNotice by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val screen = state.screen) {
            AppScreen.Origin -> OriginScreen(
                initialOrigin = prefs.origin().orEmpty(),
                api = api,
                onConnected = { origin, _ ->
                    val previous = prefs.origin()
                    prefs.saveOrigin(origin)
                    if (previous != origin) {
                        prefs.clearEmail()
                        tokenStore.clear()
                    }
                    loginNotice = null
                    state.onOriginVerified()
                },
            )
            AppScreen.Login -> LoginScreen(
                origin = prefs.origin().orEmpty(),
                initialEmail = prefs.email().orEmpty(),
                notice = loginNotice,
                api = api,
                onSignedIn = { token, email ->
                    tokenStore.saveToken(token)
                    prefs.saveEmail(email)
                    loginNotice = null
                    state.onLoggedIn()
                },
                onBack = {
                    loginNotice = null
                    state.onBack()
                },
            )
            AppScreen.Agenda -> AgendaScreen(
                origin = prefs.origin().orEmpty(),
                token = tokenStore.readToken().orEmpty(),
                api = api,
                zone = zone,
                onSessionExpired = { message ->
                    tokenStore.clear()
                    loginNotice = message
                    state.returnToLogin()
                },
                onSignedOut = {
                    tokenStore.clear()
                    prefs.clearEmail()
                    loginNotice = null
                    state.returnToLogin()
                },
            )
        }
    }
}
