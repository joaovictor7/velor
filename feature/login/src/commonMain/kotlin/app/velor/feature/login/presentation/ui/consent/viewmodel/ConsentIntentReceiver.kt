package app.velor.feature.login.presentation.ui.consent.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface ConsentIntentReceiver : IntentReceiver<ConsentIntentReceiver> {
    fun accept()
    fun cancel()
}
