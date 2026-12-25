package app.velor.core.domain.repository

import app.velor.core.domain.model.auth.AuthState
import kotlinx.coroutines.flow.StateFlow

/** Every failing operation throws an [app.velor.core.domain.model.auth.AuthError]. */
interface AuthRepository {

    /** [AuthState.Loading] until the stored session has been restored. */
    val authState: StateFlow<AuthState>

    suspend fun signIn(email: String, password: String)

    /** [nonce] is the raw value whose SHA-256 hex digest was sent to Google when the token was requested. */
    suspend fun signInWithGoogle(idToken: String, nonce: String)

    suspend fun signUp(displayName: String, email: String, password: String)

    suspend fun resendVerification()

    /** Renews the session and returns whether the e-mail of the signed-in user is verified. */
    suspend fun refreshEmailVerified(): Boolean

    /** Never reveals whether [email] has an account. */
    suspend fun sendPasswordReset(email: String)

    /** Revokes the session on the server when possible and always clears it locally. */
    suspend fun signOut()

    /** Clears the local session without calling the server. */
    suspend fun invalidateSession()

    /** Restores the session again after [AuthState.Unavailable]; does nothing in any other state. */
    suspend fun retryRestore() = Unit
}
