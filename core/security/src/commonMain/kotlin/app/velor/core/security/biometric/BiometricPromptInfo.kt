package app.velor.core.security.biometric

data class BiometricPromptInfo(
    val title: String,
    val subtitle: String? = null,
    val reason: String,
    val negativeButtonText: String,
    val allowDeviceCredential: Boolean = true,
)
