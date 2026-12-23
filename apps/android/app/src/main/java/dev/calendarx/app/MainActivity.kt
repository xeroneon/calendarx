package dev.calendarx.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.ui.theme.CalendarXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val api = ApiClient()
        val prefs = AppPrefs(this)
        val tokenStore = TokenStore(this)
        setContent {
            CalendarXTheme {
                CalendarXApp(api = api, prefs = prefs, tokenStore = tokenStore)
            }
        }
    }
}
