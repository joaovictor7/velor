package app.velor.core.domain.model.auth

sealed interface AuthState {
    data object Loading : AuthState

    data object SignedOut : AuthState

    /** The session could not be restored nor refused; `AuthRepository.retryRestore` tries again. Web only. */
    data object Unavailable : AuthState

    data class SignedIn(val user: AuthUser) : AuthState
}
