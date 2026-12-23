package dev.calendarx.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.room.Room
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.cache.CalendarCacheDatabase

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val api = ApiClient()
        val prefs = AppPrefs(this)
        val tokenStore = TokenStore(this)
        val cacheDb = Room.databaseBuilder(
            applicationContext,
            CalendarCacheDatabase::class.java,
            "calendarx-cache.db",
        ).build()
        setContent {
            CalendarXApp(
                api = api,
                prefs = prefs,
                tokenStore = tokenStore,
                cacheDb = cacheDb,
            )
        }
    }
}
