package app.velor.core.security.biometric

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorAppCancel
import platform.LocalAuthentication.LAErrorAuthenticationFailed
import platform.LocalAuthentication.LAErrorBiometryLockout
import platform.LocalAuthentication.LAErrorBiometryNotAvailable
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAErrorUserFallback
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import kotlin.coroutines.resume

internal class IosBiometricAuthenticator(
    availabilityProvider: BiometricAvailabilityProvider,
) : BiometricAuthenticator, BiometricAvailabilityProvider by availabilityProvider {

    override suspend fun authenticate(prompt: BiometricPromptInfo): BiometricResult =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val context = LAContext().apply {
                    localizedCancelTitle = prompt.negativeButtonText
                    if (!prompt.allowDeviceCredential) localizedFallbackTitle = ""
                }
                val policy = if (prompt.allowDeviceCredential) {
                    LAPolicyDeviceOwnerAuthentication
                } else {
                    LAPolicyDeviceOwnerAuthenticationWithBiometrics
                }
                continuation.invokeOnCancellation { context.invalidate() }
                context.evaluatePolicy(policy, localizedReason = prompt.reason) { success, error ->
                    if (continuation.isActive) {
                        continuation.resume(if (success) BiometricResult.Success else error.toResult())
                    }
                }
            }
        }

    private fun NSError?.toResult(): BiometricResult = when (val code = this?.code) {
        LAErrorUserCancel,
        LAErrorUserFallback,
        LAErrorSystemCancel,
        LAErrorAppCancel -> BiometricResult.Cancelled
        LAErrorAuthenticationFailed -> BiometricResult.Failed
        else -> BiometricResult.Error(reason = code.toErrorReason(), message = this?.localizedDescription)
    }

    private fun Long?.toErrorReason(): BiometricErrorReason = when (this) {
        LAErrorBiometryNotAvailable -> BiometricErrorReason.HARDWARE_UNAVAILABLE
        LAErrorBiometryNotEnrolled -> BiometricErrorReason.NOT_ENROLLED
        LAErrorPasscodeNotSet -> BiometricErrorReason.NO_DEVICE_CREDENTIAL
        LAErrorBiometryLockout -> BiometricErrorReason.LOCKED_OUT_PERMANENTLY
        else -> BiometricErrorReason.UNKNOWN
    }
}
