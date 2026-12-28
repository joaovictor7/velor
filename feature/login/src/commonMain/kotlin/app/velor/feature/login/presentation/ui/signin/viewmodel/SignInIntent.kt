package app.velor.feature.login.presentation.ui.signin.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface SignInIntent : Intent<SignInIntentReceiver> {
    data class SignIn(private val email: String, private val password: String) : SignInIntent {
        override fun execute(intentReceiver: SignInIntentReceiver) {
            intentReceiver.signIn(email, password)
        }

        override fun toString() = "SignIn"
    }

    data class ForgotPassword(private val email: String) : SignInIntent {
        override fun execute(intentReceiver: SignInIntentReceiver) {
            intentReceiver.forgotPassword(email)
        }
    }

    data object ClearError : SignInIntent {
        override fun execute(intentReceiver: SignInIntentReceiver) {
            intentReceiver.clearError()
        }
    }

    data class SetKeepSignedIn(private val keep: Boolean) : SignInIntent {
        override fun execute(intentReceiver: SignInIntentReceiver) {
            intentReceiver.setKeepSignedIn(keep)
        }
    }
}
