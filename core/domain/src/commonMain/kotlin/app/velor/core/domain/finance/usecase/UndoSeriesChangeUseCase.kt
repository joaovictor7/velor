package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.stampedAt

/**
 * Reverts an edit, a deletion or a stop of a series: the series (end date included), the changed transactions and
 * the deleted ones go back to what they were before, in a single atomic write stamped with the time of the undo.
 */
class UndoSeriesChangeUseCase(
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(saved: SavedSeries) {
        series.apply(saved.undo.stampedAt(clock.now()))
    }
}
