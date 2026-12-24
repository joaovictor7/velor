package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.rule.planStatementMove

/**
 * Turns the "next statement" mark on (NEXT) or off (PREVIOUS) for the installment [targetId] and the following ones
 * in a single atomic write, without changing any date, keeping the payment of installments marked as paid by hand.
 * The result feeds [UndoSeriesChangeUseCase]. Returns [FinanceError.TransactionNotFound] for a missing transaction or
 * series,
 * [FinanceError.NotEditableTransaction] for one that is not part of a series, [FinanceError.InvalidSeriesLink] for a
 * series that is not installments, [FinanceError.StatementNotEnabled] for an account that does not settle installments
 * on a statement (turning the mark on) and [FinanceError.StatementMoveBlocked] when the target already has the wanted
 * state, the move would count it before the statement of the account is valid or would leave it in the statement of the
 * previous installment.
 */
class MoveInstallmentStatementUseCase(
    series: TransactionSeriesRepository,
    transactions: FinancialTransactionRepository,
    accounts: FinancialAccountRepository,
    clock: FinanceClock,
) {
    private val runner = SeriesChangeRunner(series, transactions, accounts, clock)

    suspend operator fun invoke(
        targetId: String,
        direction: StatementDirection,
    ): FinanceResult<SavedSeries> = runner.run(targetId) { context ->
        planStatementMove(
            series = context.series,
            transactions = context.members,
            targetId = targetId,
            direction = direction,
            account = context.accounts.firstOrNull { it.id == context.target.accountId },
            now = context.now,
        )
    }
}
