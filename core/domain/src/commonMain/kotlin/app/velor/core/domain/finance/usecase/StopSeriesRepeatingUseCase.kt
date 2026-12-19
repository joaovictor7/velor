package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.planStopRepeating
import kotlinx.coroutines.flow.first

/**
 * Stops the monthly series of [targetId] repeating: the target and the earlier transactions stay, the pending ones
 * after it are deleted and the series gets an end date, in a single atomic write. The result feeds
 * [UndoSeriesChangeUseCase]. Returns [FinanceError.TransactionNotFound] for a missing transaction or series,
 * [FinanceError.NotEditableTransaction] for one that is not part of a series, [FinanceError.InvalidSeriesLink] for
 * installments and [FinanceError.NoChange] when the series would not change.
 */
class StopSeriesRepeatingUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(targetId: String): FinanceResult<SavedSeries> {
        val target = transactions.get(targetId) ?: return FinanceError.TransactionNotFound.failure()
        val seriesId = target.seriesId ?: return FinanceError.NotEditableTransaction.failure()
        val stored = series.get(seriesId) ?: return FinanceError.TransactionNotFound.failure()
        val current = transactions.getBySeries(seriesId)
        val now = clock.now()
        val plan = planStopRepeating(stored, current, targetId, accounts.observeAll().first(), clock.today(), now)
        return when (plan) {
            is FinanceResult.Failure -> plan
            is FinanceResult.Success -> {
                series.apply(plan.value)
                SavedSeries(plan.value, plan.value.inverse(stored, current, now)).success()
            }
        }
    }
}
