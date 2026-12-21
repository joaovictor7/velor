package app.velor.core.security.appcheck

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSError
import swiftPMImport.Velor.core.core.security.FIRAppCheck
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@OptIn(ExperimentalForeignApi::class)
internal class IosAppCheckTokenSource : AppCheckTokenSource {

    override suspend fun getToken(forceRefresh: Boolean): String = suspendCancellableCoroutine { continuation ->
        val appCheck = defaultAppCheck()
        if (appCheck == null) {
            continuation.resumeWithException(AppCheckTokenException(error = null))
        } else {
            appCheck.tokenForcingRefresh(forceRefresh) { token, error ->
                if (!continuation.isActive) return@tokenForcingRefresh
                val value = token?.token
                if (value.isNullOrEmpty()) {
                    continuation.resumeWithException(AppCheckTokenException(error))
                } else {
                    continuation.resume(value)
                }
            }
        }
    }

    // Nullable on purpose: the SDK returns nil, despite its header, when the provider cannot be created.
    private fun defaultAppCheck(): FIRAppCheck? = FIRAppCheck.appCheck()
}

internal class AppCheckTokenException(error: NSError?) :
    Exception("App Check token unavailable (domain=${error?.domain}, code=${error?.code})")
