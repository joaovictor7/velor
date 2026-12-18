package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface SignUpNameIntentReceiver : IntentReceiver<SignUpNameIntentReceiver> {
    fun continueToPassword(displayName: String, email: String)
    fun openSignIn()
}
