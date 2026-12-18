package app.velor.core.security.biometric

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorBiometryNotAvailable
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LABiometryTypeNone
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics

internal class IosBiometricAvailabilityProvider : BiometricAvailabilityProvider {

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    override suspend fun availability(): BiometricAvailability = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        val context = LAContext()
        val canEvaluate = context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error.ptr)
        if (canEvaluate) {
            BiometricAvailability.AVAILABLE
        } else {
            when (error.value?.code) {
                LAErrorBiometryNotEnrolled -> BiometricAvailability.NOT_ENROLLED
                LAErrorBiometryNotAvailable -> if (context.biometryType == LABiometryTypeNone) {
                    BiometricAvailability.NO_HARDWARE
                } else {
                    BiometricAvailability.UNSUPPORTED
                }
                else -> BiometricAvailability.UNSUPPORTED
            }
        }
    }
}
