package app.velor.core.auth.data.session

import app.velor.contract.auth.AuthSessionResponse
import app.velor.contract.auth.AuthUserDto
import app.velor.contract.consent.ConsentStatusDto
import app.velor.core.auth.data.mapper.toAuthError
import app.velor.core.auth.data.mapper.toDomain
import app.velor.core.auth.data.remote.PublicAuthApi
import app.velor.contract.error.ApiErrorCode
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthSession
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.network.model.ApiError
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

internal class SessionManager(
    private val publicApi: PublicAuthApi,
    private val storage: SessionStorage,
    private val notices: AccountNoticeRepository,
) : AuthTokenProvider {

    private val mutableState = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = mutableState.asStateFlow()

    private val session = MutableStateFlow<AuthSession?>(null)
    private val mutex = Mutex()
    private var refreshToken: String? = null
    private var userDto: AuthUserDto? = null
    private var consent: ConsentStatusDto? = null
    private val issuedTokens = LinkedHashMap<String, String>()
    private val credentialChanges = MutableStateFlow(0)
    private val refused = Channel<String>(Channel.UNLIMITED)

    val refusedUsers: Channel<String> get() = refused

    private val gone = Channel<String>(Channel.UNLIMITED)

    val goneUsers: Channel<String> get() = gone

    fun currentIdToken(): String? = session.value?.idToken

    fun currentUserId(): String? = userDto?.userId

    override suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String?): String? {
        if (mutableState.value is AuthState.Loading) mutableState.first { it !is AuthState.Loading }
        val before = session.value
        if (!forceRefresh && before.isUsable()) return before?.idToken
        return mutex.withLock {
            val current = session.value
            when {
                mutableState.value is AuthState.SignedOut -> null
                forceRefresh && rejectedToken != null && current.isUsable() && current?.idToken != rejectedToken ->
                    current?.idToken
                current != null && current != before && current.isUsable() -> current.idToken
                !forceRefresh && current.isUsable() -> current?.idToken
                else -> refreshLocked()
            }
        }
    }

    suspend fun restore() = mutex.withLock { restoreLocked() }

    suspend fun establish(response: AuthSessionResponse) = mutex.withLock { applyLocked(response) }

    suspend fun invalidate() = mutex.withLock { clearLocked() }

    suspend fun invalidateRejected(rejectedToken: String?) = mutex.withLock {
        if (credentialChanges.value > 0) return@withLock
        val current = session.value
        if (current != null && (rejectedToken == null || current.idToken != rejectedToken)) return@withLock
        clearLocked(refused = true)
    }

    suspend fun accountGone(sentToken: String?) = mutex.withLock {
        val userId = sentToken?.let { issuedTokens[it] } ?: return@withLock
        accountGoneLocked(userId)
    }

    suspend fun discardStored(userId: String) = mutex.withLock {
        if (storage.read()?.user?.userId == userId) clearLocked()
    }

    // The mutex is not held during call: the request itself asks this manager for the token and would deadlock.
    suspend fun replaceSessionAfter(call: suspend () -> AuthSessionResponse): AuthSessionResponse {
        credentialChanges.update { it + 1 }
        try {
            val response = call()
            withContext(NonCancellable) { establish(response) }
            return response
        } finally {
            credentialChanges.update { it - 1 }
        }
    }

    suspend fun updateDisplayName(displayName: String?) = mutex.withLock {
        val current = userDto ?: return@withLock
        if (mutableState.value !is AuthState.SignedIn) return@withLock
        val updated = AuthUserDto(current.userId, current.email, displayName, current.emailVerified, current.providers)
        userDto = updated
        storage.write(StoredSession(refreshToken = refreshToken, user = updated, consent = consent))
        mutableState.value = AuthState.SignedIn(updated.toDomain(consent))
    }

    suspend fun updateConsent(userId: String?, status: ConsentStatusDto) = mutex.withLock {
        val current = userDto ?: return@withLock
        if (userId != current.userId || mutableState.value !is AuthState.SignedIn) return@withLock
        if (status == consent) return@withLock
        consent = status
        storage.write(StoredSession(refreshToken = refreshToken, user = current, consent = status))
        mutableState.value = AuthState.SignedIn(current.toDomain(status))
    }

    private suspend fun restoreLocked() {
        val stored = storage.read()
        refreshToken = stored?.refreshToken
        userDto = stored?.user
        consent = stored?.consent
        if (storage.persistsRefreshToken && refreshToken == null) {
            mutableState.value = AuthState.SignedOut
            return
        }
        val cached = stored?.user?.let { AuthState.SignedIn(it.toDomain(consent)) }
        if (cached != null) mutableState.value = cached
        try {
            refreshLocked()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableState.value = cached ?: AuthState.SignedOut
        }
    }

    private suspend fun refreshLocked(): String? {
        val startedAt = nowMillis()
        val userId = userDto?.userId
        val response = try {
            publicApi.refresh(if (storage.persistsRefreshToken) refreshToken else null)
        } catch (error: ApiError) {
            if (error is ApiError.Server && error.code == ApiErrorCode.ACCOUNT_NOT_FOUND) {
                accountGoneLocked(userId)
                return null
            }
            if (error.toAuthError() is AuthError.InvalidSession) {
                if (credentialChanges.value > 0) return session.value?.idToken
                clearLocked(refused = true)
                return null
            }
            throw error
        }
        applyLocked(response)
        notices.confirmAlive(response.user.userId, startedAt)
        return response.idToken
    }

    private suspend fun applyLocked(response: AuthSessionResponse) {
        session.value = AuthSession(
            idToken = response.idToken,
            expiresAtMillis = nowMillis() + response.expiresIn * MILLIS_PER_SECOND,
        )
        if (storage.persistsRefreshToken) refreshToken = response.refreshToken ?: refreshToken
        consent = response.consent ?: consent.takeIf { userDto?.userId == response.user.userId }
        userDto = response.user
        issuedTokens[response.idToken] = response.user.userId
        if (issuedTokens.size > MAX_ISSUED_TOKENS) issuedTokens.remove(issuedTokens.keys.first())
        storage.write(StoredSession(refreshToken = refreshToken, user = response.user, consent = consent))
        mutableState.value = AuthState.SignedIn(response.user.toDomain(consent))
    }

    private suspend fun accountGoneLocked(userId: String?) {
        if (userId != null) notices.markDeletionConfirmed(userId)
        if (userId == null || userDto?.userId == userId) {
            notices.markAccountGone()
            clearLocked()
        }
        if (userId != null) gone.trySend(userId)
    }

    private suspend fun clearLocked(refused: Boolean = false) {
        val userId = userDto?.userId
        session.value = null
        refreshToken = null
        userDto = null
        consent = null
        storage.clear()
        mutableState.value = AuthState.SignedOut
        if (refused && userId != null) this.refused.trySend(userId)
    }

    private fun AuthSession?.isUsable() = this != null && !isExpiring(nowMillis(), EXPIRY_MARGIN_MILLIS)

    private fun nowMillis() = Clock.System.now().toEpochMilliseconds()

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val EXPIRY_MARGIN_MILLIS = 60_000L
        const val MAX_ISSUED_TOKENS = 16
    }
}
