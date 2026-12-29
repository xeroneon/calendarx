package dev.calendarx.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.Room
import dev.calendarx.app.auth.AppPrefs
import dev.calendarx.app.auth.TokenStore
import dev.calendarx.app.data.api.ApiClient
import dev.calendarx.app.data.cache.CalendarCacheDatabase
import dev.calendarx.app.push.NotificationChannels
import dev.calendarx.app.push.PushRules
import dev.calendarx.app.push.ReminderNotifications

class MainActivity : ComponentActivity() {

    /** Event key from a tapped reminder notification (held until the app can open it). */
    private var pendingEventKey by mutableStateOf<String?>(null)

    /** Bumped on new notification intents + permission results so Compose re-probes push state. */
    private var pushTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Channel exists before any reminder can arrive; POST_NOTIFICATIONS itself is
        // requested later at the first reminder-capable moment (never on install).
        NotificationChannels.ensureChannel(this)
        pendingEventKey = PushRules.parseEventKey(
            intent?.getStringExtra(ReminderNotifications.EXTRA_EVENT_KEY)
        )
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val api = ApiClient()
        val prefs = AppPrefs(this)
        val tokenStore = TokenStore(this)
        val cacheDb = Room.databaseBuilder(
            applicationContext,
            CalendarCacheDatabase::class.java,
            "calendarx-cache.db",
        )
            .addMigrations(CalendarCacheDatabase.MIGRATION_1_2)
            .build()
        setContent {
            CalendarXApp(
                api = api,
                prefs = prefs,
                tokenStore = tokenStore,
                cacheDb = cacheDb,
                pendingEventKey = pendingEventKey,
                onPendingEventKeyConsumed = { pendingEventKey = null },
                pushTick = pushTick,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val key = PushRules.parseEventKey(intent.getStringExtra(ReminderNotifications.EXTRA_EVENT_KEY))
        if (key != null) pendingEventKey = key
        pushTick++
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        pushTick++
    }
}