package app.velor.core.data.auth

import app.velor.core.domain.model.auth.AuthState

internal sealed interface AuthTarget {
    data object Loading : AuthTarget

    data object SignedOut : AuthTarget

    data class User(val userId: String) : AuthTarget
}

internal fun AuthState.toTarget(): AuthTarget = when (this) {
    AuthState.Loading -> AuthTarget.Loading
    AuthState.SignedOut, AuthState.Unavailable -> AuthTarget.SignedOut
    is AuthState.SignedIn -> AuthTarget.User(user.userId)
}
