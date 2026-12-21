package app.velor.core.data.sync

import app.velor.core.common.application.ApplicationRunner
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Starts the synchronization while the app is open: once the session is ready with a verified e-mail, when the app
 * comes back to the foreground and [debounce] after a local write. Nothing runs without a signed-in user
 * with a ready database. Also keeps the periodic background run scheduled while such a user is signed in and cancels
 * it otherwise. The engine joins overlapping runs and keeps the wait of a 429, so triggers never pile up requests.
 */
internal class SyncTriggers(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val store: SyncLocalStore,
    private val background: SyncBackgroundSchedule,
    private val sync: suspend () -> SyncOutcome,
    private val reporter: SyncFailureReporter,
    private val scope: CoroutineScope,
    private val debounce: Duration = DEBOUNCE,
) : ApplicationRunner, SyncTrigger {

    private class Ready(val userId: String, val generation: Long)

    private val resumed =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override fun onCreate() {
        scope.launch { keepBackgroundScheduled() }
        scope.launch {
            readyUsers().collectLatest { ready -> if (ready != null) triggerWhileReady() }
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

    private fun readyUsers(): Flow<Ready?> = combine(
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
    }.distinctUntilChanged().map { pair -> pair?.let { Ready(it.first, it.second) } }

    @OptIn(FlowPreview::class)
    private suspend fun triggerWhileReady() = coroutineScope {
        launch { run() }
        launch { resumed.collect { run() } }
        launch { localWrites().debounce(debounce).collect { run() } }
    }

    private fun localWrites(): Flow<Unit> = flow {
        var previous: Long? = null
        store.observePendingStamp().collect { stamp ->
            val before = previous
            previous = stamp
            if (before != null && stamp > before) emit(Unit)
        }
    }

    private suspend fun run() {
        try {
            sync()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            report(error)
        }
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
    }
}
