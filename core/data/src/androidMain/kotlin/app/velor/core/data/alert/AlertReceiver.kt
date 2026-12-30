package app.velor.core.data.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.velor.core.data.R

internal class AlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.data?.schemeSpecificPart ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return
        if (!AlertStore(context).consume(key)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                intent.getStringExtra(EXTRA_CHANNEL_NAME) ?: title,
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
        tapIntent(context, intent)?.let(builder::setContentIntent)
        manager.notify(key, 0, builder.build())
    }

    private fun tapIntent(context: Context, alarm: Intent): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.data = alarm.data
        launch.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        listOf(ALERT_USER_KEY, ALERT_TYPE_KEY, ALERT_DAY_KEY, ALERT_TARGETS_KEY).forEach {
            launch.putExtra(it, alarm.getStringExtra(it))
        }
        return PendingIntent.getActivity(
            context,
            0,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_TITLE = "velor_alert_title"
        const val EXTRA_BODY = "velor_alert_body"
        const val EXTRA_CHANNEL_NAME = "velor_alert_channel"
        private const val CHANNEL_ID = "velor_alerts"
    }
}
