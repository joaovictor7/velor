package app.velor.feature.settings.presentation.ui.sync.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface SyncIntentReceiver : IntentReceiver<SyncIntentReceiver> {
    fun syncNow()
}
