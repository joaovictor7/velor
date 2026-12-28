package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.provider.GoogleCredentialRequester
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

    class SignInWithGoogle(private val requester: GoogleCredentialRequester) : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.signInWithGoogle(requester)
        }
    }

    class CompleteGoogleSignIn(private val credential: GoogleCredentialResult) : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.completeGoogleSignIn(credential)
        }
    }

    data class SetKeepSignedIn(private val keep: Boolean) : WelcomeIntent {
        override fun execute(intentReceiver: WelcomeIntentReceiver) {
            intentReceiver.setKeepSignedIn(keep)
        }
    }
}
