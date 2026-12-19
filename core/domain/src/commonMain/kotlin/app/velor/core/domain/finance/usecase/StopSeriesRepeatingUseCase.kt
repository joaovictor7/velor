package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.planStopRepeating

/**
 * Stops the monthly series of [targetId] repeating: the target and the earlier transactions stay, the pending ones
 * after it are deleted and the series gets an end date, in a single atomic write. The result feeds
 * [UndoSeriesChangeUseCase]. Returns [FinanceError.TransactionNotFound] for a missing transaction or series,
 * [FinanceError.NotEditableTransaction] for one that is not part of a series, [FinanceError.InvalidSeriesLink] for
 * installments and [FinanceError.NoChange] when the series would not change.
 */
class StopSeriesRepeatingUseCase(
    series: TransactionSeriesRepository,
    transactions: FinancialTransactionRepository,
    accounts: FinancialAccountRepository,
    clock: FinanceClock,
) {
    private val runner = SeriesChangeRunner(series, transactions, accounts, clock)

    suspend operator fun invoke(targetId: String): FinanceResult<SavedSeries> = runner.run(targetId) { context ->
        planStopRepeating(
            series = context.series,
            transactions = context.members,
            targetId = targetId,
            accounts = context.accounts,
            today = context.today,
            now = context.now,
        )
    }
}
