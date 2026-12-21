package app.velor.feature.settings.presentation.ui.sync.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface SyncIntent : Intent<SyncIntentReceiver> {
    data object SyncNow : SyncIntent {
        override fun execute(intentReceiver: SyncIntentReceiver) {
            intentReceiver.syncNow()
        }
    }
}
