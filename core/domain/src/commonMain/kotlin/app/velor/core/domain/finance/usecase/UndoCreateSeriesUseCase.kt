package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository

/** Reverts [CreateSeriesUseCase]: deletes the series and every transaction it has, including later occurrences. */
class UndoCreateSeriesUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(saved: SavedSeries) {
        val seriesId = saved.write.series?.id ?: return
        val current = transactions.getBySeries(seriesId).map { it.id }
        series.apply(
            saved.undo.copy(
                deletedTransactionIds = saved.undo.deletedTransactionIds + current,
                at = clock.now(),
            ),
        )
    }
}
