package app.velor.core.domain.model.auth

data class AuthUser(
    val userId: String,
    val email: String?,
    val displayName: String?,
    val emailVerified: Boolean,
    val providers: List<AuthProvider>,
) {
    val requiresEmailVerification get() = !emailVerified && AuthProvider.PASSWORD in providers
}
