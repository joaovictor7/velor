package app.velor.feature.login.presentation.ui.consent.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface ConsentIntent : Intent<ConsentIntentReceiver> {
    data object Accept : ConsentIntent {
        override fun execute(intentReceiver: ConsentIntentReceiver) {
            intentReceiver.accept()
        }
    }

    data object Cancel : ConsentIntent {
        override fun execute(intentReceiver: ConsentIntentReceiver) {
            intentReceiver.cancel()
        }
    }
}
