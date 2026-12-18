package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface SignUpNameIntent : Intent<SignUpNameIntentReceiver> {
    data class Continue(private val displayName: String, private val email: String) : SignUpNameIntent {
        override fun execute(intentReceiver: SignUpNameIntentReceiver) {
            intentReceiver.continueToPassword(displayName, email)
        }

        override fun toString() = "Continue"
    }

    data object OpenSignIn : SignUpNameIntent {
        override fun execute(intentReceiver: SignUpNameIntentReceiver) {
            intentReceiver.openSignIn()
        }
    }
}
