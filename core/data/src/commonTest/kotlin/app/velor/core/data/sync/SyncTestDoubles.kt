package app.velor.core.data.sync

import app.velor.core.data.background.BackgroundScheduler
import app.velor.core.data.background.BackgroundWorkRequest
import app.velor.core.data.background.ScheduleResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal class FakeAuth(initial: AuthState) : AuthRepository {
    val state = MutableStateFlow(initial)
    override val authState: StateFlow<AuthState> = state

    override suspend fun signIn(email: String, password: String) = Unit
    override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit
    override suspend fun signUp(displayName: String, email: String, password: String) = Unit
    override suspend fun resendVerification() = Unit
    override suspend fun refreshEmailVerified() = true
    override suspend fun sendPasswordReset(email: String) = Unit
    override suspend fun signOut() = Unit
    override suspend fun invalidateSession() = Unit
}

internal fun verifiedUser(id: String = "user-1") =
    AuthState.SignedIn(AuthUser(id, "ana@email.com", "Ana", true, listOf(AuthProvider.PASSWORD)))

internal fun unverifiedUser(id: String = "user-1") =
    AuthState.SignedIn(AuthUser(id, "ana@email.com", "Ana", false, listOf(AuthProvider.PASSWORD)))

internal class FakeStorage(initial: FinanceStorageState = FinanceStorageState.Ready) : FinanceStorage {
    override val state = MutableStateFlow(initial)
    override val generation = MutableStateFlow(0L)
    override val keepsDataOnDevice = true

    fun move(to: FinanceStorageState) {
        state.value = to
        generation.value += 1
    }

    override suspend fun retry() = Unit
    override suspend fun recoverUnreadable() = false
}

internal class RecordingScheduler : BackgroundScheduler {
    val requests = mutableListOf<BackgroundWorkRequest>()
    val cancelled = mutableListOf<String>()

    override suspend fun enqueue(request: BackgroundWorkRequest): ScheduleResult {
        requests += request
        return ScheduleResult.ACCEPTED
    }

    override fun cancel(id: String) {
        cancelled += id
    }
}

internal class RecordingReporter : SyncFailureReporter {
    val errors = mutableListOf<Throwable>()

    override suspend fun report(error: Throwable) {
        errors += error
    }
}
