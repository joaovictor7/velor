package app.velor.shared.presentation.ui.main.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface MainIntent : Intent<MainIntentReceiver> {
    data object Resumed : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.resumed()
        }
    }

    data object NotificationsGranted : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.notificationsGranted()
        }
    }

    data class OngoingWorkVisibilityChanged(val open: Boolean) : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.ongoingWorkVisibilityChanged(open)
        }
    }

    data class SyncScreenVisibilityChanged(val visible: Boolean) : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.syncScreenVisibilityChanged(visible)
        }
    }
}
