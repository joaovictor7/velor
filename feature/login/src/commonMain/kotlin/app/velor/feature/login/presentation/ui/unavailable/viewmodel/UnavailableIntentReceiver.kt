package app.velor.feature.login.presentation.ui.unavailable.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface UnavailableIntentReceiver : IntentReceiver<UnavailableIntentReceiver> {
    fun retry()
    fun openDevServer()
}
