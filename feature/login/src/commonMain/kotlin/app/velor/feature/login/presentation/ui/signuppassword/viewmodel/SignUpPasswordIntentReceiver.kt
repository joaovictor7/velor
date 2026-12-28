package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface SignUpPasswordIntentReceiver : IntentReceiver<SignUpPasswordIntentReceiver> {
    fun signUp(displayName: String, email: String, password: String)
    fun clearError()
    fun openSignIn()
    fun setKeepSignedIn(keep: Boolean)
}
