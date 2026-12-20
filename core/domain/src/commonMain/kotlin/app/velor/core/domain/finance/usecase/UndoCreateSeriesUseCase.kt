package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.stampedAt

/**
 * Reverts [CreateSeriesUseCase] or [ConvertToSeriesUseCase]: deletes the series and every transaction it has,
 * including later occurrences, except the saved entry the conversion gives back as it was.
 */
class UndoCreateSeriesUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(saved: SavedSeries) {
        val seriesId = saved.write.series?.id ?: return
        series.exclusively {
            val given = saved.undo.upserts.map { it.id }.toSet()
            val current = transactions.getBySeries(seriesId).map { it.id }.filter { it !in given }
            val undo = saved.undo.stampedAt(clock.now())
            series.apply(undo.copy(deletedTransactionIds = undo.deletedTransactionIds + current))
        }
    }
}
