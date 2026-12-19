package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.settledOnForEntry

/**
 * Marks the transaction as paid (the payment date follows [settledOnForEntry]) or as pending again. Fails with
 * [FinanceError.TransactionNotFound], [FinanceError.NotEditableTransaction] for balance adjustments and
 * [FinanceError.FutureSettlement] when paying one dated in the future. Asking for the state it already has writes
 * nothing and fails with [FinanceError.NoChange]. The result feeds [UndoSaveTransactionUseCase].
 */
class SetTransactionSettledUseCase(
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(id: String, settled: Boolean): FinanceResult<SavedTransaction> {
        val stored = transactions.get(id) ?: return FinanceError.TransactionNotFound.failure()
        if (stored.type == TransactionType.ADJUSTMENT) return FinanceError.NotEditableTransaction.failure()
        if ((stored.settledOn != null) == settled) return FinanceError.NoChange.failure()
        val today = clock.today()
        if (settled && !canSettleEntry(stored.date, today)) return FinanceError.FutureSettlement.failure()
        val updated = stored.copy(
            settledOn = settledOnForEntry(settled, stored.date, today, stored),
            updatedAt = clock.now(),
        )
        transactions.upsert(updated)
        return FinanceResult.Success(SavedTransaction(updated, stored))
    }
}
