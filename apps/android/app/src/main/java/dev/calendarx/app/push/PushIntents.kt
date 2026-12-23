package dev.calendarx.app.push

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Intents fired by the Settings notifications row actions (design §4.10). */
object PushIntents {

    /** System notification settings for CalendarX (blocked-permission state). */
    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /**
     * Fire the UnifiedPush distributor link intent (`unifiedpush://link`, the same
     * deep link the connector's LinkActivity uses) so an installed distributor/picker
     * handles it; fall back to the UnifiedPush distributor page when none is installed.
     */
    fun openDistributorSettings(context: Context) {
        val picker = Intent(Intent.ACTION_VIEW, Uri.parse("unifiedpush://link"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(picker) }.isSuccess
        if (!opened) {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://unifiedpush.org/users/distributors/"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(web) }
        }
    }
}
