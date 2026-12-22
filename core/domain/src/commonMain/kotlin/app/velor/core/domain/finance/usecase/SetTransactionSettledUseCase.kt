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
import app.velor.core.domain.finance.rule.isOverdue
import app.velor.core.domain.finance.rule.markPending
import app.velor.core.domain.finance.rule.paymentDateOnOwnDate
import app.velor.core.domain.finance.rule.settledOnForEntry

/** When an overdue entry that is not an installment was paid; only the person knows. */
enum class OverduePayment { ON_ITS_DATE, TODAY }

/**
 * Marks the transaction as paid or as pending again. An installment, whatever its date, keeps it and is paid on that
 * same date. An entry that is not an installment is paid today, moving to today when dated in the future; an overdue
 * one needs [OverduePayment] (paid on its own date, or moved to today): without it nothing is written and it fails
 * with [FinanceError.PaymentDateRequired]. The month of a monthly occurrence never changes. An installment that would
 * fall back on the statement of its account leaves the statement (`autoSettle` off), so it really is pending; asking
 * for pending on one that is on the statement does exactly that. Fails with [FinanceError.TransactionNotFound],
 * [FinanceError.NotEditableTransaction] for balance adjustments and [FinanceError.NoChange], writing nothing, when it
 * already has the asked state.
 * The result feeds [UndoSaveTransactionUseCase].
 */
class SetTransactionSettledUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(
        id: String,
        settled: Boolean,
        overduePayment: OverduePayment? = null,
    ): FinanceResult<SavedTransaction> {
        val stored = transactions.get(id) ?: return FinanceError.TransactionNotFound.failure()
        if (stored.type == TransactionType.ADJUSTMENT) return FinanceError.NotEditableTransaction.failure()
        val today = clock.today()
        val now = clock.now()
        val ledger = Ledger(listOfNotNull(accounts.get(stored.accountId)), listOf(stored), today)
        val updated = if (settled) {
            if (stored.settledOn != null) return FinanceError.NoChange.failure()
            val overdue = !stored.isInstallment && ledger.isOverdue(stored)
            if (overdue && overduePayment == null) return FinanceError.PaymentDateRequired.failure()
            val movesToToday = !stored.isInstallment &&
                (stored.date > today || (overdue && overduePayment == OverduePayment.TODAY))
            val date = if (movesToToday) today else stored.date
            stored.copy(
                date = date,
                settledOn = if (overdue && !movesToToday) {
                    paymentDateOnOwnDate(date)
                } else {
                    settledOnForEntry(true, date, today, stored)
                },
                updatedAt = now,
            )
        } else {
            stored.markPending(ledger, now).also {
                if (it.copy(updatedAt = stored.updatedAt) == stored) return FinanceError.NoChange.failure()
            }
        }
        transactions.upsert(updated)
        return FinanceResult.Success(SavedTransaction(updated, stored))
    }
}
