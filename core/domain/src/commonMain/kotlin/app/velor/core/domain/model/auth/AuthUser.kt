package app.velor.core.domain.model.auth

import app.velor.core.domain.model.consent.ConsentStatus

data class AuthUser(
    val userId: String,
    val email: String?,
    val displayName: String?,
    val emailVerified: Boolean,
    val providers: List<AuthProvider>,
    val consent: ConsentStatus? = null,
) {
    val requiresEmailVerification get() = !emailVerified && AuthProvider.PASSWORD in providers

    private val requiresConsent get() = consent?.required == true

    val startDestination
        get() = when {
            requiresEmailVerification -> StartDestination.CHECK_EMAIL
            requiresConsent -> StartDestination.CONSENT
            else -> StartDestination.HOME
        }
}
