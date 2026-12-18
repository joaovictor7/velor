package app.velor.core.security.biometric

import androidx.compose.runtime.Composable
import org.koin.compose.koinInject

/**
 * Creates a [BiometricAuthenticator] bound to the platform host of the composition.
 *
 * On Android the host must be a `FragmentActivity`, otherwise an [IllegalStateException] is thrown.
 * On iOS the app Info.plist must declare `NSFaceIDUsageDescription`.
 * On Web every request reports [BiometricAvailability.UNSUPPORTED].
 */
@Composable
expect fun rememberBiometricAuthenticator(
    availabilityProvider: BiometricAvailabilityProvider = koinInject(),
): BiometricAuthenticator
