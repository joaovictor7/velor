package app.velor.core.security.biometric

/**
 * Checks and requests user presence through the platform biometric facility.
 * Platforms without one report [BiometricAvailability.UNSUPPORTED].
 */
interface BiometricAuthenticator : BiometricAvailabilityProvider {
    /** Suspends until the user finishes the prompt; cancelling the calling coroutine dismisses it. */
    suspend fun authenticate(prompt: BiometricPromptInfo): BiometricResult
}

interface BiometricAvailabilityProvider {
    /** Reports whether biometric authentication can be used now; device credentials are not considered. */
    suspend fun availability(): BiometricAvailability
}
