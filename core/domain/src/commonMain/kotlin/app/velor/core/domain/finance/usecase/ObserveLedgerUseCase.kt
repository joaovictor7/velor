package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.LedgerReading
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
 * With [readings], accounts and transactions come from one read of both, so the ledger never mixes the two moments of a
 * write that changes both; without it each is observed on its own.
 */
class ObserveLedgerUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    dispatcher: CoroutineDispatcher,
    private val generation: StateFlow<Long> = MutableStateFlow(0L),
    private val idleTimeout: Duration = 5.seconds,
    private val principalCurrency: Flow<String> = flowOf(FinanceLimits.DEFAULT_CURRENCY),
    private val readings: LedgerReadingRepository? = null,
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
        combine(
            readings?.observe()
                ?: combine(accounts.observeAll(), transactions.observeAll()) { list, entries ->
                    LedgerReading(list, entries)
                },
            clock.observeToday(),
            principalCurrency,
        ) { reading, today, currency ->
            Ledger(reading.accounts, reading.transactions, today, currency, reading.unreadRecords)
        }
            .map<Ledger, Reading> { Reading.Success(current, it) }
            .catch { emit(Reading.Failure(current, it)) }
    }
}
