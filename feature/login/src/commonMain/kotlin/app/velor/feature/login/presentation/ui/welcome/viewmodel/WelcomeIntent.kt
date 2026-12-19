package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface WelcomeIntent : Intent<WelcomeIntentReceiver> {
    data object OpenSignIn : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.openSignIn()
        }
    }

    data object OpenSignUp : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.openSignUp()
        }
    }

    data object OpenDevServer : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.openDevServer()
        }
    }
}
