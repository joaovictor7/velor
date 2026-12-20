package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.rule.toLastAccess
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the summary shown on the sign-in screen up to date while a user is signed in, writing it a moment after the
 * ledger changes. Runs until cancelled and starts over, after [retryDelay], when reading the ledger fails.
 * [discardOfOtherUsers] removes the summary of another user as soon as someone else signs in, without waiting for
 * the user database to open.
 */
class RecordLastAccessUseCase(
    private val observeLedger: ObserveLedgerUseCase,
    private val snapshots: LastAccessSnapshotRepository,
    private val authRepository: AuthRepository,
    private val dispatcher: CoroutineDispatcher,
    private val settleTime: Duration = 1.seconds,
    private val retryDelay: Duration = 30.seconds,
) {
    private val saveLock = Mutex()
    private var haltedUserId: String? = null

    /** Waits for a save in progress and never saves for [userId] again; other users are not affected. */
    suspend fun halt(userId: String) = saveLock.withLock { haltedUserId = userId }

    suspend fun discardOfOtherUsers() {
        authRepository.authState
            .map { (it as? AuthState.SignedIn)?.user?.userId }
            .distinctUntilChanged()
            .collect { userId ->
                if (userId != null && snapshots.getSnapshot()?.userId != userId) snapshots.clear()
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend operator fun invoke() {
        authRepository.authState
            .map { (it as? AuthState.SignedIn)?.user?.userId }
            .distinctUntilChanged()
            .flatMapLatest { userId -> if (userId == null) emptyFlow() else record(userId) }
            .collect()
    }

    @OptIn(FlowPreview::class)
    private fun record(userId: String): Flow<Unit> = flow {
        emitAll(
            observeLedger()
                .debounce(settleTime)
                .map { it.toLastAccess(userId) }
                .distinctUntilChanged()
                .flowOn(dispatcher)
                .map { saveLock.withLock { if (haltedUserId != userId) snapshots.save(it) } },
        )
    }.retryWhen { _, _ ->
        delay(retryDelay)
        true
    }
}
