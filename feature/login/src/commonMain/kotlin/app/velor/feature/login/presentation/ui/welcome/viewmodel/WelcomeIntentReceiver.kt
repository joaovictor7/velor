package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface WelcomeIntentReceiver : IntentReceiver<WelcomeIntentReceiver> {
    fun openSignIn()
    fun openSignUp()
    fun openDevServer()
}
