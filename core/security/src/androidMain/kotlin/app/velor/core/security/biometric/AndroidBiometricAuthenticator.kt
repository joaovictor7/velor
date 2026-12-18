package app.velor.core.security.biometric

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

internal class AndroidBiometricAuthenticator(
    private val activity: FragmentActivity,
    availabilityProvider: BiometricAvailabilityProvider,
) : BiometricAuthenticator, BiometricAvailabilityProvider by availabilityProvider {

    override suspend fun authenticate(prompt: BiometricPromptInfo): BiometricResult =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val executor = ContextCompat.getMainExecutor(activity)
                val biometricPrompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            if (continuation.isActive) continuation.resume(BiometricResult.Success)
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (continuation.isActive) continuation.resume(errorCode.toResult(errString.toString()))
                        }
                    }
                )
                continuation.invokeOnCancellation { executor.execute { biometricPrompt.cancelAuthentication() } }
                biometricPrompt.authenticate(prompt.toPromptInfo())
            }
        }

    private fun BiometricPromptInfo.toPromptInfo(): BiometricPrompt.PromptInfo =
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(reason)
            .setAllowedAuthenticators(allowedAuthenticators(allowDeviceCredential))
            .apply { if (!allowDeviceCredential) setNegativeButtonText(negativeButtonText) }
            .build()

    // BIOMETRIC_STRONG | DEVICE_CREDENTIAL is rejected by the library on API 28 and 29.
    private fun allowedAuthenticators(allowDeviceCredential: Boolean): Int = when {
        !allowDeviceCredential -> BIOMETRIC_STRONG
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        else -> BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }

    private fun Int.toResult(message: String): BiometricResult = when (this) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED -> BiometricResult.Cancelled
        else -> BiometricResult.Error(reason = toErrorReason(), message = message)
    }

    private fun Int.toErrorReason(): BiometricErrorReason = when (this) {
        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricErrorReason.HARDWARE_UNAVAILABLE
        BiometricPrompt.ERROR_HW_NOT_PRESENT -> BiometricErrorReason.NO_HARDWARE
        BiometricPrompt.ERROR_NO_BIOMETRICS -> BiometricErrorReason.NOT_ENROLLED
        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricErrorReason.NO_DEVICE_CREDENTIAL
        BiometricPrompt.ERROR_LOCKOUT -> BiometricErrorReason.LOCKED_OUT
        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricErrorReason.LOCKED_OUT_PERMANENTLY
        BiometricPrompt.ERROR_TIMEOUT -> BiometricErrorReason.TIMED_OUT
        BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED -> BiometricErrorReason.SECURITY_UPDATE_REQUIRED
        else -> BiometricErrorReason.UNKNOWN
    }
}
