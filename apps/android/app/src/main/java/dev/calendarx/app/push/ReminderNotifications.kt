package dev.calendarx.app.push

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dev.calendarx.app.MainActivity

/**
 * Builds and posts the visible reminder for a UnifiedPush message. Tapping the
 * notification opens [MainActivity] with the event key extra, which routes to the
 * item detail sheet once the app is signed in and connected.
 */
object ReminderNotifications {

    const val EXTRA_EVENT_KEY = PushRules.EXTRA_EVENT_KEY
    private const val TAG = "event-reminders"

    @JvmStatic
    fun show(context: Context, payload: ReminderPayload) {
        NotificationChannels.ensureChannel(context)
        if (!NotificationChannels.hasNotificationPermission(context)) return

        val eventKey = PushRules.parseEventKey(payload.eventKey)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (eventKey != null) putExtra(EXTRA_EVENT_KEY, eventKey)
        }
        val pending = PendingIntent.getActivity(
            context,
            eventKey?.hashCode() ?: 0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification: Notification = Notification.Builder(context, NotificationChannels.EVENT_REMINDERS)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setSmallIcon(NotificationChannels.ICON)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Reuse the tag per event so repeated nudges to the same event replace each
        // other instead of stacking; no key → a rotating id.
        if (eventKey != null) {
            manager.notify(TAG, eventKey.hashCode(), notification)
        } else {
            manager.notify((System.currentTimeMillis() and 0x7fffffff).toInt(), notification)
        }
    }

    /** Geofenced (arrival/departure) reminder posted locally when a fence is crossed. */
    @JvmStatic
    fun showGeofence(context: Context, eventUid: String?, title: String, body: String, fenceId: String) {
        NotificationChannels.ensureChannel(context)
        if (!NotificationChannels.hasNotificationPermission(context)) return

        val eventKey = PushRules.parseEventKey(eventUid)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (eventKey != null) putExtra(EXTRA_EVENT_KEY, eventKey)
        }
        val pending = PendingIntent.getActivity(
            context,
            (eventKey ?: fenceId).hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification: Notification = Notification.Builder(context, NotificationChannels.EVENT_REMINDERS)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(NotificationChannels.ICON)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(TAG, fenceId.hashCode(), notification)
    }

    fun fromPushContent(content: ByteArray?): ReminderPayload =
        PushRules.parseReminderPayload(content?.let { String(it, Charsets.UTF_8) })
}
