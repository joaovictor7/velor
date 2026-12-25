package app.velor.core.testing.finance

import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeStorageAuthRepository(userId: String) : AuthRepository {
    override val authState = MutableStateFlow<AuthState>(signedIn(userId))

    fun use(userId: String) {
        authState.value = signedIn(userId)
    }

    fun load() {
        authState.value = AuthState.Loading
    }

    override suspend fun signIn(email: String, password: String) = Unit

    override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

    override suspend fun signUp(displayName: String, email: String, password: String) = Unit

    override suspend fun resendVerification() = Unit

    override suspend fun refreshEmailVerified() = true

    override suspend fun sendPasswordReset(email: String) = Unit

    override suspend fun signOut() {
        authState.value = AuthState.SignedOut
    }

    override suspend fun invalidateSession() = Unit

    private companion object {
        fun signedIn(userId: String) = AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList()))
    }
}
