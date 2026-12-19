package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.planOccurrenceDeletion
import kotlinx.coroutines.flow.first

/**
 * Deletes the transaction [targetId] of a series ("only this" or "this and next") with [planOccurrenceDeletion], in a
 * single atomic write; settled transactions stay. A monthly series deleted "this and next" ends before the target. The
 * result feeds [UndoSeriesChangeUseCase]. Returns [FinanceError.TransactionNotFound] for a missing transaction or
 * series, [FinanceError.NotEditableTransaction] for one that is not part of a series and the plan's error otherwise.
 */
class DeleteSeriesOccurrenceUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(targetId: String, scope: SeriesScope): FinanceResult<SavedSeries> {
        val target = transactions.get(targetId) ?: return FinanceError.TransactionNotFound.failure()
        val seriesId = target.seriesId ?: return FinanceError.NotEditableTransaction.failure()
        val stored = series.get(seriesId) ?: return FinanceError.TransactionNotFound.failure()
        val current = transactions.getBySeries(seriesId)
        val now = clock.now()
        val plan = planOccurrenceDeletion(
            series = stored,
            transactions = current,
            targetId = targetId,
            scope = scope,
            accounts = accounts.observeAll().first(),
            today = clock.today(),
            now = now,
        )
        return when (plan) {
            is FinanceResult.Failure -> plan
            is FinanceResult.Success -> {
                series.apply(plan.value)
                SavedSeries(plan.value, plan.value.inverse(stored, current, now)).success()
            }
        }
    }
}
