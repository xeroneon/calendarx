package dev.calendarx.app.push

import org.unifiedpush.android.connector.FailedReason
import org.unifiedpush.android.connector.PushService
import org.unifiedpush.android.connector.data.PushEndpoint
import org.unifiedpush.android.connector.data.PushMessage

/**
 * CalendarX's UnifiedPush connector endpoint (plan §4). Declared in the manifest
 * with the `org.unifiedpush.android.connector.PUSH_EVENT` intent-filter and
 * `android:exported="false"` — only the connector's own receiver reaches it.
 *
 * The connector library handles the distributor intents (NEW_ENDPOINT /
 * REGISTRATION_FAILED / UNREGISTERED / MESSAGE) and calls back here:
 *  - NEW_ENDPOINT → persist endpoint + PUT /api/v1/push/subscription;
 *  - MESSAGE → parse `{title, body, eventKey?}` and post on `event-reminders`;
 *  - UNREGISTERED (distributor loss) → clear endpoint + DELETE server copy;
 *  - REGISTRATION_FAILED → drop back to the off state.
 */
class UnifiedPushService : PushService() {

    override fun onNewEndpoint(endpoint: PushEndpoint, instance: String) {
        PushRegistrar.onNewEndpoint(applicationContext, endpoint.url)
    }

    override fun onMessage(message: PushMessage, instance: String) {
        val app = applicationContext
        // A push that raced with the user turning reminders off is dropped.
        if (!PushStore(app).read().enabled) return
        ReminderNotifications.show(app, ReminderNotifications.fromPushContent(message.content))
    }

    override fun onRegistrationFailed(reason: FailedReason, instance: String) {
        PushRegistrar.onRegistrationFailed(applicationContext, reason.name)
    }

    override fun onUnregistered(instance: String) {
        PushRegistrar.onUnregistered(applicationContext)
    }
}
