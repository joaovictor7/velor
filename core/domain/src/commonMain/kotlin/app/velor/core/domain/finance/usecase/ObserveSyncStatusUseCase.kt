package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.SyncState
import app.velor.core.domain.finance.sync.SyncStatus
import app.velor.core.domain.finance.sync.needsSyncAttention
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * The synchronization as the screens read it. Emits only while the storage of the signed-in user is ready, and again
 * every [recheck] so a pending change that grows old turns the attention dot on without any other event.
 * [connectivity] is the live internet state: without it the phase is [SyncPhase.Offline], and with it back the phase
 * leaves Offline by itself, even if the last run failed for lack of network. Without [keepsDataOnDevice], that
 * failure stays as [SyncFailure.Network] until a run succeeds, since the data may never have been received.
 */
class ObserveSyncStatusUseCase(
    private val auth: AuthRepository,
    private val store: SyncLocalStore,
    private val sync: SyncNowUseCase,
    private val clock: FinanceClock,
    private val connectivity: Flow<Boolean>,
    private val keepsDataOnDevice: Boolean = true,
    private val recheck: Duration = 15.minutes,
) {
    fun observe(): Flow<SyncStatus> = combine(
        auth.authState,
        store.observeState(),
        sync.observePending(),
        sync.isRunning,
        combine(connectivity, ticker()) { online, _ -> online },
    ) { authState, state, pending, running, online ->
        val unverified = (authState as? AuthState.SignedIn)?.user?.requiresEmailVerification == true
        val phase = phase(unverified, running, online, state, pending.sendable)
        SyncStatus(
            phase = phase,
            sendable = pending.sendable,
            lastSuccessAt = state.lastSuccessAt,
            failure = if (phase == SyncPhase.Failed) failure(state.lastErrorCode) else null,
            needsAttention = needsSyncAttention(phase, pending.sendable, state.lastSuccessAt, clock.now()),
            byType = pending.byType,
            unsendable = pending.unsendable,
        )
    }.distinctUntilChanged()

    private fun ticker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(recheck)
        }
    }

    private fun phase(unverified: Boolean, running: Boolean, online: Boolean, state: SyncState, sendable: Int) = when {
        unverified || state.lastErrorCode == SyncNowUseCase.CODE_EMAIL_NOT_VERIFIED -> SyncPhase.EmailNotVerified
        running -> SyncPhase.Running
        !online -> SyncPhase.Offline
        state.lastErrorCode == SyncNowUseCase.CODE_UPDATE_REQUIRED -> SyncPhase.UpdateRequired
        state.lastErrorCode != null && !isWaitingForNetwork(state.lastErrorCode) -> SyncPhase.Failed
        sendable > 0 -> SyncPhase.Pending
        else -> SyncPhase.Synced
    }

    private fun isWaitingForNetwork(code: String?) = keepsDataOnDevice && code == SyncNowUseCase.CODE_NETWORK

    private fun failure(code: String?) = when (code) {
        SyncNowUseCase.CODE_NETWORK -> SyncFailure.Network
        SyncNowUseCase.CODE_RATE_LIMITED -> SyncFailure.RateLimited
        SyncNowUseCase.CODE_SESSION -> SyncFailure.Session
        SyncNowUseCase.CODE_INVALID_ITEMS -> SyncFailure.InvalidItems
        else -> SyncFailure.Server
    }
}
