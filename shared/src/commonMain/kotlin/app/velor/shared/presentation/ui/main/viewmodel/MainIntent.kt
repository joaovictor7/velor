package app.velor.shared.presentation.ui.main.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface MainIntent : Intent<MainIntentReceiver> {
    data object FetchRemoteConfig : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.fetchRemoteConfig()
        }
    }

    data object Resumed : MainIntent {
        override fun execute(intentReceiver: MainIntentReceiver) {
            intentReceiver.resumed()
        }
    }
}
