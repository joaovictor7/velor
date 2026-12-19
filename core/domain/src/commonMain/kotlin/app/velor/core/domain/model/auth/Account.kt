package app.velor.core.domain.model.auth

data class Account(
    val userId: String,
    val email: String?,
    val emailVerified: Boolean,
    val providers: List<AuthProvider>,
    val createdAt: String,
)
