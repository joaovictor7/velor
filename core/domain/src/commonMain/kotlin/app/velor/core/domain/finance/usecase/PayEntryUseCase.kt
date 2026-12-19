package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType

/**
 * Marks one transaction as paid from a list row and hands back how to revert it. Asking again for an id that is still
 * being paid does nothing ([Outcome.InProgress]), so a double tap writes once. Failures reading or writing are thrown.
 */
class PayEntryUseCase(
    private val setSettled: SetTransactionSettledUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
) {
    private val paying = mutableSetOf<String>()

    suspend operator fun invoke(id: String): Outcome {
        if (!paying.add(id)) return Outcome.InProgress
        try {
            return when (val result = setSettled(id, true)) {
                is FinanceResult.Success -> Outcome.Paid(
                    income = result.value.transaction.type == TransactionType.INCOME,
                    undo = { undoSave(result.value) },
                )
                is FinanceResult.Failure ->
                    if (result.error == FinanceError.NoChange) Outcome.Unchanged else Outcome.Failed
            }
        } finally {
            paying.remove(id)
        }
    }

    sealed interface Outcome {
        data object InProgress : Outcome
        data object Unchanged : Outcome
        data object Failed : Outcome
        class Paid(val income: Boolean, val undo: suspend () -> Unit) : Outcome
    }
}
