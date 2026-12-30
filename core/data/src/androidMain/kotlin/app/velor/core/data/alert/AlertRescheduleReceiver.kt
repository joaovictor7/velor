package app.velor.core.data.alert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform

internal class AlertRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                KoinPlatform.getKoin().get<AlertReplanSchedule>().schedule()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Logger.w(tag = TAG) { "Could not ask for a new alert plan: ${error::class.simpleName}" }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "AlertRescheduleReceiver"
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
