package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository

/** Reverts [SaveTransactionUseCase]: deletes what it created, or writes back what it edited. */
class UndoSaveTransactionUseCase(
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(saved: SavedTransaction) {
        val previous = saved.previous
        if (previous == null) {
            transactions.delete(saved.transaction.id, clock.now())
        } else {
            transactions.upsert(previous.copy(updatedAt = clock.now()))
        }
    }
}
