package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.dateInMonth
import app.velor.core.domain.finance.rule.isOverdue
import app.velor.core.domain.finance.rule.markPending
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate

/** When an overdue entry that is not an installment was paid; only the person knows. */
enum class OverduePayment { ON_ITS_DATE, TODAY }

/**
 * Marks the transaction as paid or as pending again. An installment, whatever its date, keeps it. An entry that is not
 * an installment also keeps it, except one dated in the future, which moves to today; an overdue one needs
 * [OverduePayment] (paid on its own date, or moved to today): without it nothing is written and it fails
 * with [FinanceError.PaymentDateRequired]. The month of a monthly occurrence never changes. An installment that would
 * fall back on the statement of its account leaves the statement (`autoSettle` off), so it really is pending; asking
 * for pending on one that is on the statement does exactly that. A paid occurrence of a recurring series dated before
 * its scheduled day (paid in advance) goes back to that day when marked as pending; it keeps its date when the series
 * cannot be read. Fails with [FinanceError.TransactionNotFound],
 * [FinanceError.NotEditableTransaction] for balance adjustments and [FinanceError.NoChange], writing nothing, when it
 * already has the asked state.
 * The result feeds [UndoSaveTransactionUseCase].
 */
class SetTransactionSettledUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val series: TransactionSeriesRepository,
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
            if (stored.settled) return FinanceError.NoChange.failure()
            val overdue = !stored.isInstallment && ledger.isOverdue(stored)
            if (overdue && overduePayment == null) return FinanceError.PaymentDateRequired.failure()
            val movesToToday = !stored.isInstallment &&
                (stored.date > today || (overdue && overduePayment == OverduePayment.TODAY))
            stored.copy(date = if (movesToToday) today else stored.date, settled = true, updatedAt = now)
        } else {
            val pending = stored.markPending(ledger, now)
            if (pending.copy(updatedAt = stored.updatedAt) == stored) return FinanceError.NoChange.failure()
            if (stored.settled) pending.copy(date = pendingDate(stored)) else pending
        }
        transactions.upsert(updated)
        return FinanceResult.Success(SavedTransaction(updated, stored))
    }

    private suspend fun pendingDate(transaction: FinancialTransaction): LocalDate {
        val month = transaction.occurrenceMonth ?: return transaction.date
        val owner = try {
            transaction.seriesId?.let { series.get(it) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        return if (owner?.kind?.isRecurring == true) {
            maxOf(transaction.date, dateInMonth(month, owner.dayOfMonth))
        } else {
            transaction.date
        }
    }
}
