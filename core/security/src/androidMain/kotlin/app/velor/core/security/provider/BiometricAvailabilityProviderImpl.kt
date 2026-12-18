package app.velor.core.security.provider

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import app.velor.core.security.biometric.BiometricAvailability
import app.velor.core.security.biometric.BiometricAvailabilityProvider

internal class BiometricAvailabilityProviderImpl(
    private val context: Context,
) : BiometricAvailabilityProvider {

    override suspend fun availability(): BiometricAvailability =
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NO_HARDWARE
            else -> BiometricAvailability.UNSUPPORTED
        }
}
