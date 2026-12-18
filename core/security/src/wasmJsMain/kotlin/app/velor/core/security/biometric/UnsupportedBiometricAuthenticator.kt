package app.velor.core.security.biometric

internal class UnsupportedBiometricAvailabilityProvider : BiometricAvailabilityProvider {
    override suspend fun availability(): BiometricAvailability = BiometricAvailability.UNSUPPORTED
}

internal class UnsupportedBiometricAuthenticator(
    availabilityProvider: BiometricAvailabilityProvider,
) : BiometricAuthenticator, BiometricAvailabilityProvider by availabilityProvider {

    override suspend fun authenticate(prompt: BiometricPromptInfo): BiometricResult =
        BiometricResult.Error(
            reason = BiometricErrorReason.UNSUPPORTED,
            message = "Biometric authentication is not supported on this platform",
        )
}
