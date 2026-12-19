package app.velor.visual

import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Session of a fictional local user: starts signed in, never touches the network. */
class FakeAuthRepository(private val user: AuthUser) : AuthRepository {

    private val state = MutableStateFlow<AuthState>(AuthState.SignedIn(user))

    override val authState: StateFlow<AuthState> = state

    fun signInLocal() {
        state.value = AuthState.SignedIn(user)
    }

    fun signOutLocal() {
        state.value = AuthState.SignedOut
    }

    override suspend fun signIn(email: String, password: String) = signInLocal()

    override suspend fun signUp(displayName: String, email: String, password: String) = signInLocal()

    override suspend fun resendVerification() = Unit

    override suspend fun refreshEmailVerified() = true

    override suspend fun sendPasswordReset(email: String) = Unit

    override suspend fun signOut() = signOutLocal()

    override suspend fun invalidateSession() = signOutLocal()
}
