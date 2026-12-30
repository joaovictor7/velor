package app.velor.shared

import android.content.Intent
import app.velor.core.data.alert.alertTapFrom
import app.velor.core.domain.finance.provider.AlertTapCenter
import org.koin.mp.KoinPlatform

fun handleAlertIntent(intent: Intent) {
    val tap = alertTapFrom(intent) ?: return
    KoinPlatform.getKoin().get<AlertTapCenter>().open(tap)
}
