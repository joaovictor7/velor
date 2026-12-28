package app.velor.feature.login.presentation.ui.signin.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface SignInIntentReceiver : IntentReceiver<SignInIntentReceiver> {
    fun signIn(email: String, password: String)
    fun forgotPassword(email: String)
    fun clearError()
    fun setKeepSignedIn(keep: Boolean)
}
