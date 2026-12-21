package app.velor.core.security.google

import app.velor.core.domain.provider.GoogleSignInSupport
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import swiftPMImport.Velor.core.core.security.GIDSignIn
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalForeignApi::class)
internal class IosGoogleSignInSupport(private val configProvider: IosGoogleSignInConfigProvider) :
    GoogleSignInSupport {

    override val isAvailable: Boolean get() = configProvider.config != null

    override suspend fun clearCredentialState() {
        if (!isAvailable) return
        try {
            withContext(Dispatchers.Main.immediate) { GIDSignIn.sharedInstance.signOut() }
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Exception) {
        }
    }
}
