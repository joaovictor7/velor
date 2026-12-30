package app.velor.shared.presentation.ui.main.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

interface MainIntentReceiver : IntentReceiver<MainIntentReceiver> {
    fun resumed()
    fun ongoingWorkVisibilityChanged(open: Boolean)
    fun notificationsGranted()
    fun syncScreenVisibilityChanged(visible: Boolean)
}
