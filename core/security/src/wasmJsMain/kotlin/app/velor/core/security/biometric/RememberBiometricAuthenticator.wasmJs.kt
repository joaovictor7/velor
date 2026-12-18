package app.velor.core.security.biometric

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberBiometricAuthenticator(
    availabilityProvider: BiometricAvailabilityProvider,
): BiometricAuthenticator = remember(availabilityProvider) { UnsupportedBiometricAuthenticator(availabilityProvider) }
