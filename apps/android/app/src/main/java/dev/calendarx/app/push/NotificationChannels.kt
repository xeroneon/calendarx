package dev.calendarx.app.push

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dev.calendarx.app.R

/**
 * CalendarX notification foundation (parallel to the wrapper's Card A):
 * the single `event-reminders` channel (IMPORTANCE_HIGH) and the Android 13+
 * `POST_NOTIFICATIONS` runtime permission. The channel is created eagerly at
 * launch (idempotent); the permission is requested only at the first
 * reminder-capable moment (enabling reminders / saving an event with a reminder),
 * never on install.
 */
object NotificationChannels {

    /** Stable channel id shared by reminders and the UP arrival path. */
    const val EVENT_REMINDERS = PushRules.CHANNEL_ID

    /** White status-bar glyph; Android uses it as an alpha mask. */
    val ICON = R.drawable.ic_stat_calendar

    @JvmStatic
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(EVENT_REMINDERS) != null) return
        val channel = NotificationChannel(
            EVENT_REMINDERS,
            context.getString(R.string.notification_channel_event_reminders),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_event_reminders_desc)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    @JvmStatic
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @JvmStatic
    fun requestNotificationPermission(activity: Activity) {
        if (hasNotificationPermission(activity)) {
            ensureChannel(activity)
            return
        }
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            PERMISSION_REQUEST_POST_NOTIFICATIONS,
        )
    }

    const val PERMISSION_REQUEST_POST_NOTIFICATIONS = 4201
}

/** Unwraps the hosting Activity from a Compose [Context]. */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
