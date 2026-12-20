package app.velor.core.auth.data.repository

import app.velor.core.auth.data.mapper.mapAuthErrors
import app.velor.core.auth.data.remote.PublicAuthApi
import app.velor.core.auth.data.remote.SecuredAuthApi
import app.velor.core.auth.data.session.SessionManager
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

internal class AuthRepositoryImpl(
    private val publicApi: PublicAuthApi,
    private val securedApi: SecuredAuthApi,
    private val sessionManager: SessionManager,
    private val notices: AccountNoticeRepository,
) : AuthRepository {

    override val authState: StateFlow<AuthState> = sessionManager.state

    override suspend fun signIn(email: String, password: String) = mapAuthErrors {
        val startedAt = Clock.System.now().toEpochMilliseconds()
        val response = publicApi.signIn(email, password)
        withContext(NonCancellable) {
            sessionManager.establish(response)
            notices.clearPasswordChanged()
            notices.clearAccountGone()
            notices.confirmAlive(response.user.userId, startedAt)
            val pending = notices.get().pendingEmailChange
            val anotherUser = pending?.userId != response.user.userId
            if (pending != null && (anotherUser || pending.newEmail.equals(email.trim(), ignoreCase = true))) {
                notices.clearPendingEmailChange()
            }
        }
    }

    override suspend fun signUp(displayName: String, email: String, password: String) = mapAuthErrors {
        val response = publicApi.signUp(displayName, email, password)
        withContext(NonCancellable) {
            sessionManager.establish(response)
            notices.clearPasswordChanged()
            notices.clearAccountGone()
        }
    }

    override suspend fun resendVerification() = mapAuthErrors {
        securedApi.sendVerification()
    }

    override suspend fun refreshEmailVerified(): Boolean = mapAuthErrors {
        sessionManager.getIdToken(forceRefresh = true) ?: throw AuthError.InvalidSession()
        (authState.value as? AuthState.SignedIn)?.user?.emailVerified == true
    }

    override suspend fun sendPasswordReset(email: String) = mapAuthErrors {
        publicApi.sendPasswordReset(email)
    }

    override suspend fun signOut() {
        try {
            securedApi.signOut()
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Throwable) {
        } finally {
            withContext(NonCancellable) { sessionManager.invalidate() }
        }
    }

    override suspend fun invalidateSession() = sessionManager.invalidate()
}
