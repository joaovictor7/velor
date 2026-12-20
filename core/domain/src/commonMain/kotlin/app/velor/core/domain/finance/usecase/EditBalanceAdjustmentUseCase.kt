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
import kotlinx.datetime.LocalDate

/**
 * What the person can change in a balance adjustment: the signed [amountCents], the [date] and the [description].
 * [type] and [accountId], when given, must be the ones the adjustment already has.
 */
data class AdjustmentEdit(
    val id: String,
    val amountCents: Long,
    val date: LocalDate,
    val description: String = "",
    val type: TransactionType = TransactionType.ADJUSTMENT,
    val accountId: String? = null,
)

/**
 * Edits the amount, date and description of the balance adjustment, in a single write; it stays paid. The result
 * feeds [UndoSaveTransactionUseCase]. Returns [FinanceError.TransactionNotFound] for a missing entry,
 * [FinanceError.NotEditableTransaction] for one that is not an adjustment, [FinanceError.AdjustmentTypeLocked] and
 * [FinanceError.AdjustmentAccountLocked] when the edit changes the type or the account,
 * [FinanceError.FutureSettlement] for a date in the future and the validation error otherwise.
 */
class EditBalanceAdjustmentUseCase(
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(edit: AdjustmentEdit): FinanceResult<SavedTransaction> {
        val stored = transactions.get(edit.id) ?: return FinanceError.TransactionNotFound.failure()
        if (stored.type != TransactionType.ADJUSTMENT) return FinanceError.NotEditableTransaction.failure()
        if (edit.type != TransactionType.ADJUSTMENT) return FinanceError.AdjustmentTypeLocked.failure()
        if (edit.accountId != null && edit.accountId != stored.accountId) {
            return FinanceError.AdjustmentAccountLocked.failure()
        }
        val today = clock.today()
        if (!canSettleEntry(edit.date, today)) return FinanceError.FutureSettlement.failure()
        val updated = stored.copy(
            amountCents = edit.amountCents,
            date = edit.date,
            settledOn = settledOnForEntry(true, edit.date, today, stored),
            description = edit.description,
            updatedAt = clock.now(),
        )
        return when (val validated = updated.validated()) {
            is FinanceResult.Failure -> validated
            is FinanceResult.Success -> {
                transactions.upsert(validated.value)
                FinanceResult.Success(SavedTransaction(validated.value, stored))
            }
        }
    }
}
