package app.velor.core.data.alert

import android.content.Intent
import app.velor.core.domain.finance.model.AlertTap

fun alertTapFrom(intent: Intent): AlertTap? =
    if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else alertTapOf(intent::getStringExtra)
