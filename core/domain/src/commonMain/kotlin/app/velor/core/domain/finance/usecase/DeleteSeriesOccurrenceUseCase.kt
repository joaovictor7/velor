package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.planOccurrenceDeletion

/**
 * Deletes the transaction [targetId] of a series ("only this", "this and next" or the whole series) with
 * [planOccurrenceDeletion], in a single atomic write; paid transactions stay, except when the whole series goes. A
 * monthly series deleted "this and next" ends before the target. The result feeds [UndoSeriesChangeUseCase]. Returns
 * [FinanceError.TransactionNotFound] for a missing transaction or series, [FinanceError.NotEditableTransaction] for
 * one that is not part of a series and the plan's error otherwise.
 */
class DeleteSeriesOccurrenceUseCase(
    series: TransactionSeriesRepository,
    transactions: FinancialTransactionRepository,
    accounts: FinancialAccountRepository,
    clock: FinanceClock,
) {
    private val runner = SeriesChangeRunner(series, transactions, accounts, clock)

    suspend operator fun invoke(targetId: String, scope: SeriesScope): FinanceResult<SavedSeries> =
        runner.run(targetId) { context ->
            planOccurrenceDeletion(
                series = context.series,
                transactions = context.members,
                targetId = targetId,
                scope = scope,
                accounts = context.accounts,
                today = context.today,
                now = context.now,
            )
        }
}
