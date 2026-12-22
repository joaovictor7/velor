package app.velor.core.security.google

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import app.velor.core.domain.provider.GoogleSignInSupport
import kotlin.coroutines.cancellation.CancellationException

internal class AndroidGoogleSignInSupport(private val context: Context) : GoogleSignInSupport {

    override val isAvailable: Boolean get() = context.googleWebClientId() != null

    override suspend fun clearCredentialState() {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Exception) {
        }
    }
}
