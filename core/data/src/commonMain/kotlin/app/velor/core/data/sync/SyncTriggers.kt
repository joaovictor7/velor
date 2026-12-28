package app.velor.core.data.sync

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Starts the synchronization while the app is open: once the session is ready with a verified e-mail, when the app
 * comes back to the foreground and [debounce] after a local write. Nothing runs without a signed-in user
 * with a ready database. Also keeps the periodic background run scheduled while such a user is signed in and cancels
 * it otherwise. The engine keeps the wait of a 429. Coming back to the app during a run is answered by that run when it
 * completes within [MAX_ANSWERING_RUN] and leaves nothing to send, so the several signals of one return synchronize
 * once; otherwise a single run follows, as after a run that the system suspended together with the app. A local write during a run starts another only if something is still waiting to be sent.
 *
 * A run that could not reach the server, got a server error, lost its user or was interrupted is repeated after each of
 * [retryDelays] and then left for the next trigger. A rate limited run is repeated after the wait the server asked for.
 * A trigger during a wait synchronizes at once and starts the sequence over.
 */
internal class SyncTriggers(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val store: SyncLocalStore,
    private val background: SyncBackgroundSchedule,
    private val sync: suspend () -> SyncOutcome,
    private val isRunning: StateFlow<Boolean>,
    private val hasPendingCurrency: suspend () -> Boolean,
    private val clock: FinanceClock,
    private val reporter: SyncFailureReporter,
    private val scope: CoroutineScope,
    private val debounce: Duration = DEBOUNCE,
    private val retryDelays: List<Duration> = RETRY_DELAYS,
) : ApplicationRunner, SyncTrigger {

    private val resumed =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override fun onCreate() {
        scope.launch { keepBackgroundScheduled() }
        scope.launch {
            readiness().collectLatest { ready -> if (ready) triggerWhileReady() }
        }
    }

    override fun onAppResumed() {
        resumed.tryEmit(Unit)
    }

    private suspend fun keepBackgroundScheduled() {
        auth.authState
            .filter { it !is AuthState.Loading }
            .map { state -> (state as? AuthState.SignedIn)?.user?.takeIf { !it.requiresEmailVerification }?.userId }
            .distinctUntilChanged()
            .collect { userId ->
                try {
                    if (userId == null) background.cancel() else background.schedule()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    report(error)
                }
            }
    }

    private fun readiness(): Flow<Boolean> = combine(
        auth.authState,
        storage.state,
        storage.generation,
    ) { state, opened, generation ->
        val user = (state as? AuthState.SignedIn)?.user
        if (user != null && !user.requiresEmailVerification && opened == FinanceStorageState.Ready) {
            user.userId to generation
        } else {
            null
        }
    }.distinctUntilChanged().map { it != null }

    @OptIn(FlowPreview::class)
    private suspend fun triggerWhileReady(): Unit = coroutineScope {
        val triggers = Channel<Unit>(Channel.CONFLATED)
        launch { resumed.collect { triggers.send(Unit) } }
        launch {
            localWrites().debounce(debounce).collect {
                isRunning.first { !it }
                if (hasPendingChanges()) triggers.send(Unit)
            }
        }
        var retries = 0
        while (true) {
            val startedAt = clock.now()
            val outcome = run()
            val isRecent = clock.now() - startedAt in Duration.ZERO..MAX_ANSWERING_RUN
            val askedMeanwhile = triggers.tryReceive().isSuccess
            val answered = isRecent && outcome is SyncOutcome.Completed && !hasPendingChanges()
            if (askedMeanwhile && !answered) {
                retries = 0
                continue
            }
            val wait = when {
                outcome is SyncOutcome.RateLimited -> outcome.retryAfter.coerceAtLeast(MIN_RATE_LIMIT_WAIT)
                outcome.isRetried() -> retryDelays.getOrNull(retries)
                else -> null
            }
            val triggered = if (wait == null) {
                triggers.receive()
                true
            } else {
                withTimeoutOrNull(wait) { triggers.receive() } != null
            }
            retries = when {
                triggered -> 0
                outcome is SyncOutcome.RateLimited -> retries
                else -> retries + 1
            }
        }
    }

    private suspend fun hasPendingChanges() = try {
        store.observePendingStamp().first() > 0 || hasPendingCurrency()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        report(error)
        true
    }

    private fun SyncOutcome?.isRetried() = this == SyncOutcome.ServerError || this == SyncOutcome.Offline ||
        this == SyncOutcome.OwnerChanged || this == SyncOutcome.Interrupted

    private fun localWrites(): Flow<Unit> = flow {
        var previous: Long? = null
        store.observePendingStamp().collect { stamp ->
            val before = previous
            previous = stamp
            if (before != null && stamp > before) emit(Unit)
        }
    }

    private suspend fun run(): SyncOutcome? = try {
        sync()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        report(error)
        null
    }

    private suspend fun report(error: Exception) {
        try {
            reporter.report(error)
        } catch (reporting: CancellationException) {
            throw reporting
        } catch (reporting: Exception) {
            return
        }
    }

    companion object {
        val DEBOUNCE = 10.seconds
        val RETRY_DELAYS = listOf(5.seconds, 15.seconds, 45.seconds)
        val MAX_ANSWERING_RUN = 30.seconds
        private val MIN_RATE_LIMIT_WAIT = 5.seconds
    }
}
