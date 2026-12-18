package app.velor.core.security.biometric

/** Outcome of [BiometricAuthenticator.authenticate]; [Failed] is only reported where a bad attempt ends the prompt. */
sealed interface BiometricResult {
    data object Success : BiometricResult

    data object Cancelled : BiometricResult

    data object Failed : BiometricResult

    data class Error(val reason: BiometricErrorReason, val message: String? = null) : BiometricResult
}

enum class BiometricErrorReason {
    HARDWARE_UNAVAILABLE,
    NO_HARDWARE,
    NOT_ENROLLED,
    NO_DEVICE_CREDENTIAL,
    LOCKED_OUT,
    LOCKED_OUT_PERMANENTLY,
    TIMED_OUT,
    SECURITY_UPDATE_REQUIRED,
    UNSUPPORTED,
    UNKNOWN,
}
