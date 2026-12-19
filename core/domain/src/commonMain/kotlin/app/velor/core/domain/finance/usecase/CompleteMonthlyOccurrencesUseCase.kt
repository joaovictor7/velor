package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.occurrencesFrom
import app.velor.core.domain.finance.rule.validatedAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Creates the monthly occurrences that are still missing, through the current month plus the horizon of the rule and
 * up to the end of each series, also for series that ended while the app stayed closed. Occurrences that exist, and
 * the ones the person deleted, are left alone, so running it again changes nothing. Two runs never overlap: the second
 * waits for the first.
 */
class CompleteMonthlyOccurrencesUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    private val mutex = Mutex()

    suspend operator fun invoke() = mutex.withLock {
        val today = clock.today()
        val now = clock.now()
        val missing = series.getMonthly().flatMap { monthly ->
            val existing = transactions.getBySeries(monthly.id).mapNotNull { it.occurrenceMonth }.toSet()
            monthly.occurrencesFrom(today, ids, now).filter { it.occurrenceMonth !in existing }
        }
        if (missing.isEmpty()) return@withLock
        val valid = (missing.validatedAll() as? FinanceResult.Success)?.value ?: return@withLock
        transactions.insertMissing(valid)
    }
}
