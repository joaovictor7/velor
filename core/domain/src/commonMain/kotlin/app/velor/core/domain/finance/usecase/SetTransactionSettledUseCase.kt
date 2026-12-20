package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.markPending
import app.velor.core.domain.finance.rule.settledOnForEntry

/**
 * Marks the transaction as paid (the payment date follows [settledOnForEntry]) or as pending again. An installment that
 * would fall back on the statement of its account leaves the statement (`autoSettle` off), so it really is pending;
 * asking for pending on one that is on the statement does exactly that. Fails with [FinanceError.TransactionNotFound],
 * [FinanceError.NotEditableTransaction] for balance adjustments and [FinanceError.FutureSettlement] when paying one
 * dated in the future, except an installment of a purchase, which can be paid ahead: it is paid today and keeps its
 * date and the month it counts in. Asking for the state it already has writes nothing and fails with
 * [FinanceError.NoChange].
 * The result feeds [UndoSaveTransactionUseCase].
 */
class SetTransactionSettledUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(id: String, settled: Boolean): FinanceResult<SavedTransaction> {
        val stored = transactions.get(id) ?: return FinanceError.TransactionNotFound.failure()
        if (stored.type == TransactionType.ADJUSTMENT) return FinanceError.NotEditableTransaction.failure()
        val today = clock.today()
        val now = clock.now()
        val updated = if (settled) {
            if (stored.settledOn != null) return FinanceError.NoChange.failure()
            if (!canSettleEntry(stored.date, today, stored.isInstallment)) {
                return FinanceError.FutureSettlement.failure()
            }
            stored.copy(settledOn = settledOnForEntry(true, stored.date, today, stored), updatedAt = now)
        } else {
            val ledger = Ledger(listOfNotNull(accounts.get(stored.accountId)), listOf(stored), today)
            stored.markPending(ledger, now).also {
                if (it.copy(updatedAt = stored.updatedAt) == stored) return FinanceError.NoChange.failure()
            }
        }
        transactions.upsert(updated)
        return FinanceResult.Success(SavedTransaction(updated, stored))
    }
}
