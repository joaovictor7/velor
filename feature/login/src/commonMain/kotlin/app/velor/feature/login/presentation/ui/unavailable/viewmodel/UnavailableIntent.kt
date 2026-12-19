package app.velor.feature.login.presentation.ui.unavailable.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface UnavailableIntent : Intent<UnavailableIntentReceiver> {
    data object Retry : UnavailableIntent {
        override fun execute(intentReceiver: UnavailableIntentReceiver) {
            intentReceiver.retry()
        }
    }

    data object OpenDevServer : UnavailableIntent {
        override fun execute(intentReceiver: UnavailableIntentReceiver) {
            intentReceiver.openDevServer()
        }
    }
}
