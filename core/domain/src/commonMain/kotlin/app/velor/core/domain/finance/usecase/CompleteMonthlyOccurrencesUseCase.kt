package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.occurrencesFrom
import app.velor.core.domain.finance.rule.validatedAll

/**
 * Creates the monthly occurrences that are still missing, through the current month plus the horizon of the rule and
 * up to the end of each series, also for series that ended while the app stayed closed. Occurrences that exist, and
 * the ones the person deleted, are left alone, so running it again changes nothing. The port reads the series and
 * writes in one atomic operation, so a series deleted, stopped or edited before it never gets stale occurrences and
 * two runs never overlap. A series with an invalid occurrence is skipped without stopping the others.
 */
class CompleteMonthlyOccurrencesUseCase(
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke() {
        val today = clock.today()
        val now = clock.now()
        series.completeMonthly { monthly, existing ->
            if (monthly.validated() is FinanceResult.Failure) return@completeMonthly emptyList()
            val missing = monthly.occurrencesFrom(today, ids, now, existing)
            (missing.validatedAll() as? FinanceResult.Success)?.value.orEmpty()
        }
    }
}
