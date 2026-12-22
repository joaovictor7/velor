package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.FinanceClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/**
 * Marks one transaction as paid, or as pending again, from a list row, and hands back how to revert it. The caller
 * says the state it wants ([paid]), never "toggle". Asking again for an id that is still being changed does nothing
 * ([Outcome.InProgress]), and neither does asking for the opposite of a change made a moment ago (a double tap on the
 * circle that became a check does not pay and unpay), while the same state again is [Outcome.Unchanged]. The first
 * ask is never delayed. Paying an overdue entry without saying when it was paid writes nothing
 * ([Outcome.PaymentDateRequired]). Failures reading or writing are thrown.
 */
class SettleEntryUseCase(
    private val setSettled: SetTransactionSettledUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val clock: FinanceClock,
) {
    private val changing = mutableSetOf<String>()
    private val lastChange = mutableMapOf<String, Change>()

    suspend operator fun invoke(id: String, paid: Boolean, overduePayment: OverduePayment? = null): Outcome {
        if (!changing.add(id)) return Outcome.InProgress
        try {
            val now = clock.now()
            lastChange.values.removeAll { !it.guards(now) }
            if (lastChange[id]?.let { it.paid != paid } == true) return Outcome.InProgress
            return when (val result = setSettled(id, paid, overduePayment)) {
                is FinanceResult.Success -> {
                    lastChange[id] = Change(paid, now)
                    val income = result.value.transaction.type == TransactionType.INCOME
                    val undo: suspend () -> Unit = { undoSave(result.value) }
                    val movedToToday = result.value.previous?.date != result.value.transaction.date
                    if (paid) Outcome.Paid(income, movedToToday, undo) else Outcome.MarkedPending(income, undo)
                }
                is FinanceResult.Failure -> when (result.error) {
                    FinanceError.NoChange -> Outcome.Unchanged
                    FinanceError.PaymentDateRequired -> Outcome.PaymentDateRequired
                    else -> Outcome.Failed
                }
            }
        } finally {
            changing.remove(id)
        }
    }

    private class Change(val paid: Boolean, val at: Instant) {
        fun guards(now: Instant) = (now - at).let { it >= Duration.ZERO && it < REVERSAL_GUARD }
    }

    sealed interface Outcome {
        data object InProgress : Outcome
        data object Unchanged : Outcome
        data object Failed : Outcome
        data object PaymentDateRequired : Outcome
        class Paid(val income: Boolean, val movedToToday: Boolean, val undo: suspend () -> Unit) : Outcome
        class MarkedPending(val income: Boolean, val undo: suspend () -> Unit) : Outcome
    }

    private companion object {
        val REVERSAL_GUARD = 600.milliseconds
    }
}
