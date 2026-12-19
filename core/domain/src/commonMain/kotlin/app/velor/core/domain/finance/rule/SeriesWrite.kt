package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Instant

/**
 * One atomic change of a series and its transactions. [restoreSeries] and [restoredTransactionIds] bring deleted
 * rows back before the [upserts] are written; deletions come last.
 */
data class SeriesWrite(
    val series: TransactionSeries?,
    val deleteSeries: Boolean = false,
    val restoreSeries: Boolean = false,
    val upserts: List<FinancialTransaction> = emptyList(),
    val deletedTransactionIds: Set<String> = emptySet(),
    val restoredTransactionIds: Set<String> = emptySet(),
    val at: Instant,
)

/** This write as of [at]: the series and the transactions it writes carry [at] as their update time. */
fun SeriesWrite.stampedAt(at: Instant): SeriesWrite = copy(
    series = series?.copy(updatedAt = at),
    upserts = upserts.map { it.copy(updatedAt = at) },
    at = at,
)

/**
 * The write that undoes this one, for "Desfazer". [previousSeries] and [previousTransactions] are the series and the
 * transactions (those this write changes) as they were before it. What the write created is deleted, what it
 * deleted is restored and what it changed gets its previous content, including the previous end date of the series.
 */
fun SeriesWrite.inverse(
    previousSeries: TransactionSeries?,
    previousTransactions: List<FinancialTransaction>,
    at: Instant,
): SeriesWrite {
    val before = previousTransactions.associateBy { it.id }
    val createdSeries = series != null && previousSeries == null && !deleteSeries
    return SeriesWrite(
        series = if (series == null) null else previousSeries?.copy(updatedAt = at) ?: series,
        deleteSeries = createdSeries,
        restoreSeries = deleteSeries && previousSeries != null,
        upserts = upserts.mapNotNull { before[it.id]?.copy(updatedAt = at) },
        deletedTransactionIds = upserts.map { it.id }.filter { it !in before }.toSet(),
        restoredTransactionIds = deletedTransactionIds,
        at = at,
    )
}
