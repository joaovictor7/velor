package app.velor.core.auth.data.repository

import app.velor.core.auth.data.mapper.mapAuthErrors
import app.velor.core.auth.data.mapper.toDto
import app.velor.contract.auth.AuthSessionResponse
import app.velor.core.auth.data.remote.PublicAuthApi
import app.velor.core.auth.data.remote.SecuredAuthApi
import app.velor.core.auth.data.session.SessionManager
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.domain.provider.LegalDocumentsProvider
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class AuthRepositoryImpl(
    private val publicApi: PublicAuthApi,
    private val securedApi: SecuredAuthApi,
    private val sessionManager: SessionManager,
    private val notices: AccountNoticeRepository,
    private val googleSignInSupport: GoogleSignInSupport,
    private val legalDocumentsProvider: LegalDocumentsProvider,
    private val keepSignedInRepository: KeepSignedInRepositoryImpl,
) : AuthRepository {

    override val authState: StateFlow<AuthState> = sessionManager.state

    override suspend fun signIn(email: String, password: String) = mapAuthErrors {
        keepSignedInRepository.withLockedChoice { keepSignedIn ->
            val startedAt = Clock.System.now().toEpochMilliseconds()
            val response = publicApi.signIn(email, password, keepSignedIn)
            establishSignedIn(response, startedAt, email.trim())
        }
    }

    override suspend fun signInWithGoogle(idToken: String, nonce: String) = mapAuthErrors {
        keepSignedInRepository.withLockedChoice { keepSignedIn ->
            val startedAt = Clock.System.now().toEpochMilliseconds()
            val response = publicApi.signInWithGoogle(idToken, nonce, keepSignedIn)
            establishSignedIn(response, startedAt, response.user.email)
        }
    }

    private suspend fun establishSignedIn(response: AuthSessionResponse, startedAt: Long, signedInEmail: String?) =
        withContext(NonCancellable) {
            sessionManager.establish(response)
            keepSignedInRepository.uncheck()
            notices.clearPasswordChanged()
            notices.clearAccountGone()
            notices.saveUnsentChanges(0)
            notices.confirmAlive(response.user.userId, startedAt)
            val pending = notices.get().pendingEmailChange
            val anotherUser = pending?.userId != response.user.userId
            val sameEmail = signedInEmail != null && pending?.newEmail.equals(signedInEmail, ignoreCase = true)
            if (pending != null && (anotherUser || sameEmail)) notices.clearPendingEmailChange()
        }

    override suspend fun signUp(displayName: String, email: String, password: String) = mapAuthErrors {
        keepSignedInRepository.withLockedChoice { keepSignedIn ->
            val accepted = legalDocumentsProvider.documents.versions.map { it.toDto() }
            val response = publicApi.signUp(displayName, email, password, accepted, keepSignedIn)
            withContext(NonCancellable) {
                sessionManager.establish(response)
                keepSignedInRepository.uncheck()
                notices.clearPasswordChanged()
                notices.clearAccountGone()
                notices.saveUnsentChanges(0)
            }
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

    override suspend fun retryRestore() = sessionManager.retryRestore()

    override suspend fun signOut() {
        try {
            sessionManager.signOut { securedApi.signOut() }
        } finally {
            withContext(NonCancellable) { clearGoogleCredentialState() }
        }
    }

    override suspend fun invalidateSession() {
        withContext(NonCancellable) {
            sessionManager.end()
            clearGoogleCredentialState()
        }
    }

    private suspend fun clearGoogleCredentialState() {
        try {
            googleSignInSupport.clearCredentialState()
        } catch (ignored: Throwable) {
        }
    }
}
