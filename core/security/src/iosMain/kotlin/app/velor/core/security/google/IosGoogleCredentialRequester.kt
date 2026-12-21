package app.velor.core.security.google

import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import app.velor.core.domain.provider.GoogleCredentialRequester
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import swiftPMImport.Velor.core.core.security.GIDConfiguration
import swiftPMImport.Velor.core.core.security.GIDSignIn
import swiftPMImport.Velor.core.core.security.GIDSignInResult
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
internal class IosGoogleCredentialRequester(private val config: IosGoogleSignInConfig) : GoogleCredentialRequester {

    override suspend fun request(nonce: GoogleNonce): GoogleCredentialResult =
        withContext<GoogleCredentialResult>(Dispatchers.Main.immediate) {
            val presenter = topViewController() ?: return@withContext GoogleCredentialResult.Unavailable
            suspendCancellableCoroutine<GoogleCredentialResult> { continuation ->
                val signIn = GIDSignIn.sharedInstance
                signIn.configuration = GIDConfiguration(
                    clientID = config.clientId,
                    serverClientID = config.serverClientId,
                )
                signIn.signInWithPresentingViewController(
                    presentingViewController = presenter,
                    hint = null,
                    additionalScopes = null,
                    nonce = nonce.hashed,
                ) { result, error ->
                    if (continuation.isActive) continuation.resume(result.toCredential(error, nonce))
                }
            }
        }

    private fun GIDSignInResult?.toCredential(error: NSError?, nonce: GoogleNonce): GoogleCredentialResult {
        if (error != null) return googleSignInErrorResult(error.domain, error.code)
        val token = this?.user?.idToken?.tokenString
        return if (token.isNullOrEmpty()) GoogleCredentialResult.Failure(null) else {
            GoogleCredentialResult.Success(token, nonce.raw)
        }
    }

    private fun topViewController(): UIViewController? {
        @Suppress("DEPRECATION")
        var top = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (top?.presentedViewController != null) top = top.presentedViewController
        return top
    }
}
