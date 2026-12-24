package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.rule.Ledger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The [Ledger] over every account and transaction not deleted, as of today, renewed on every change and when the
 * date changes. The ledger is built on [dispatcher].
 *
 * The read is shared: however many collectors there are, accounts and transactions are read once and one [Ledger] is
 * built for each change. The read stops [idleTimeout] after the last collector leaves, and its result is dropped.
 * Whatever was read from a database other than the current one (the user left or changed, see [generation]) is never
 * delivered. The ledger carries the [principalCurrency] and is rebuilt when it changes. A read error is thrown to
 * every collector at the time, and collecting again reads anew.
 *
 * A transaction or an account with a local change waiting to be sent is flagged in [Ledger.unsentTransactionIds] and
 * [Ledger.unsentAccountIds] unless its id is in [refusedIds] (the server refused it, so a new run will not send it).
 *
 * Accounts and transactions come from one read of both ([readings]), so the ledger never mixes the two moments of a
 * write that changes both.
 *
 * Nothing is delivered for a database until [awaitFirstSync] returns for its generation; a read already delivering is
 * never held again.
 */
class ObserveLedgerUseCase(
    private val readings: LedgerReadingRepository,
    private val clock: FinanceClock,
    dispatcher: CoroutineDispatcher,
    private val generation: StateFlow<Long> = MutableStateFlow(0L),
    private val idleTimeout: Duration = 5.seconds,
    private val principalCurrency: Flow<String> = flowOf(FinanceLimits.DEFAULT_CURRENCY),
    private val refusedIds: Flow<Set<String>> = flowOf(emptySet()),
    private val awaitFirstSync: suspend (generation: Long) -> Unit = {},
) {
    private sealed class Reading(val generation: Long) {
        class Success(generation: Long, val ledger: Ledger) : Reading(generation)

        class Failure(generation: Long, val error: Throwable) : Reading(generation)
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val lock = Mutex()
    private val latest = MutableStateFlow<Reading?>(null)
    private var collectors = 0
    private var reading: Job? = null
    private var idle: Job? = null

    operator fun invoke(): Flow<Ledger> = flow {
        join()
        try {
            emitAll(
                combine(generation, latest) { current, reading -> reading?.takeIf { it.generation == current } }
                    .filterNotNull()
                    .map { reading ->
                        when (reading) {
                            is Reading.Success -> reading.ledger
                            is Reading.Failure -> throw reading.error
                        }
                    },
            )
        } finally {
            withContext(NonCancellable) { leave() }
        }
    }

    private suspend fun join() = lock.withLock {
        collectors++
        idle?.cancel()
        idle = null
        val failed = (latest.value as? Reading.Failure)?.generation == generation.value
        if (reading?.isActive != true || failed) {
            reading?.cancel()
            latest.value = null
            reading = scope.launch { read().collect { latest.value = it } }
        }
    }

    private suspend fun leave() = lock.withLock {
        collectors--
        if (collectors == 0) idle = scope.launch { stopWhenIdle() }
    }

    private suspend fun stopWhenIdle() {
        delay(idleTimeout)
        lock.withLock {
            if (collectors == 0) {
                reading?.cancel()
                reading = null
                latest.value = null
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun read(): Flow<Reading> = generation.flatMapLatest { current ->
        val ledgers = combine(
            readings.observe(),
            clock.observeToday(),
            principalCurrency,
            refusedIds,
        ) { reading, today, currency, refused ->
            Ledger(
                accounts = reading.accounts,
                transactions = reading.transactions,
                today = today,
                principalCurrency = currency,
                unsentTransactionIds = reading.unsentTransactionIds - refused,
                unsentAccountIds = reading.unsentAccountIds - refused,
            )
        }
        flow {
            awaitFirstSync(current)
            emitAll(ledgers)
        }
            .map<Ledger, Reading> { Reading.Success(current, it) }
            .catch { emit(Reading.Failure(current, it)) }
    }
}
