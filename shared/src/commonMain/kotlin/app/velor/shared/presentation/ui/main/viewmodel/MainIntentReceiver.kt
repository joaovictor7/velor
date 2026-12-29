package app.velor.shared.presentation.ui.main.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

interface MainIntentReceiver : IntentReceiver<MainIntentReceiver> {
    fun resumed()
    fun syncScreenVisibilityChanged(visible: Boolean)
}
