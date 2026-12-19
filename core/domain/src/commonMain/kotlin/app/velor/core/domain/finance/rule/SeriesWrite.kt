package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Instant

data class SeriesWrite(
    val series: TransactionSeries?,
    val deleteSeries: Boolean = false,
    val upserts: List<FinancialTransaction> = emptyList(),
    val deletedTransactionIds: Set<String> = emptySet(),
    val at: Instant,
)
