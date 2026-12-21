package app.velor.core.domain.model.auth

import app.velor.core.domain.model.consent.ConsentStatus

data class Account(
    val userId: String,
    val email: String?,
    val emailVerified: Boolean,
    val providers: List<AuthProvider>,
    val createdAt: String,
    val consent: ConsentStatus? = null,
)
