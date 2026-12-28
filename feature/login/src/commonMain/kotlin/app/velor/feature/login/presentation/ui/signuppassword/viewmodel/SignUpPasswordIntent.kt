package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface SignUpPasswordIntent : Intent<SignUpPasswordIntentReceiver> {
    data class SignUp(
        private val displayName: String,
        private val email: String,
        private val password: String,
    ) : SignUpPasswordIntent {
        override fun execute(intentReceiver: SignUpPasswordIntentReceiver) {
            intentReceiver.signUp(displayName, email, password)
        }

        override fun toString() = "SignUp"
    }

    data object ClearError : SignUpPasswordIntent {
        override fun execute(intentReceiver: SignUpPasswordIntentReceiver) {
            intentReceiver.clearError()
        }
    }

    data object OpenSignIn : SignUpPasswordIntent {
        override fun execute(intentReceiver: SignUpPasswordIntentReceiver) {
            intentReceiver.openSignIn()
        }
    }

    data class SetKeepSignedIn(private val keep: Boolean) : SignUpPasswordIntent {
        override fun execute(intentReceiver: SignUpPasswordIntentReceiver) {
            intentReceiver.setKeepSignedIn(keep)
        }
    }
}
