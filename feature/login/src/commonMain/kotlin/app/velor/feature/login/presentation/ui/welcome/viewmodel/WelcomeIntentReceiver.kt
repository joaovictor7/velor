package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.provider.GoogleCredentialRequester
import app.velor.core.ui.interfaces.IntentReceiver

internal interface WelcomeIntentReceiver : IntentReceiver<WelcomeIntentReceiver> {
    fun openSignIn()
    fun openSignUp()
    fun openDevServer()
    fun signInWithGoogle(requester: GoogleCredentialRequester)
    fun completeGoogleSignIn(credential: GoogleCredentialResult)
    fun setKeepSignedIn(keep: Boolean)
}
