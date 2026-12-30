package app.velor.core.data.alert

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlin.time.Clock

internal class AndroidSystemAlerts(private val context: Context) : SystemAlerts {

    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    private val store = AlertStore(context)

    override fun replace(upcoming: List<PreparedAlert>, due: List<PreparedAlert>) = store.locked {
        val bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        val plan = alarmPlan(upcoming, due, store.read(), bootCount, Clock.System.now())
        plan.cancelled.forEach(::cancel)
        store.save(plan.armed.map { it.key }, bootCount)
        plan.armed.forEach(::set)
    }

    override fun cancelAll() = store.locked {
        store.read().keys.forEach(::cancel)
        store.save(emptyList(), bootCount = 0)
        context.getSystemService(NotificationManager::class.java).cancelAll()
    }

    private fun set(alert: PreparedAlert) {
        val intent = alarmIntent(alert.key)
            .putExtra(AlertReceiver.EXTRA_TITLE, alert.message.title)
            .putExtra(AlertReceiver.EXTRA_BODY, alert.message.body)
            .putExtra(AlertReceiver.EXTRA_CHANNEL_NAME, alert.channelName)
        alert.payload.forEach { (name, value) -> intent.putExtra(name, value) }
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            alert.notifyAt.toEpochMilliseconds(),
            PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    private fun cancel(key: String) {
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            alarmIntent(key),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarms.cancel(pending)
        pending.cancel()
    }

    private fun alarmIntent(key: String) =
        Intent(context, AlertReceiver::class.java).setData(Uri.fromParts(ALARM_SCHEME, key, null))

    private companion object {
        const val ALARM_SCHEME = "velor-alert"
    }
}
