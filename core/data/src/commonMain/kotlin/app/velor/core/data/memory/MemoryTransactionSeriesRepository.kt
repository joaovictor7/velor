package app.velor.core.data.memory

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.YearMonth

internal class MemoryTransactionSeriesRepository(
    private val storage: MemoryFinanceStorage,
) : TransactionSeriesRepository {
    private val lock = Mutex()

    override fun observeAll(): Flow<List<TransactionSeries>> = storage.observe { it.series }.map { it.live }

    override suspend fun get(id: String): TransactionSeries? = storage.read { it.series.get(id) }

    override suspend fun completeMonthly(
        missingFor: (series: TransactionSeries, existingMonths: Set<YearMonth>) -> List<FinancialTransaction>,
    ) {
        lock.withLock {
            storage.write { data ->
                val months = HashMap<String, HashSet<YearMonth>>()
                data.transactions.values.forEach { row ->
                    val seriesId = row.value.seriesId
                    val month = row.value.occurrenceMonth
                    if (seriesId != null && month != null) months.getOrPut(seriesId) { HashSet() }.add(month)
                }
                val missing = data.series.live.filter { it.kind.isRecurring }
                    .flatMap { missingFor(it, months[it.id].orEmpty()) }
                data.copy(transactions = data.transactions.change { missing.forEach { insertMissing(it) } })
            }
        }
    }

    override suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { block() }

    override suspend fun apply(write: SeriesWrite) = storage.write { data ->
        data.copy(
            series = data.series.change {
                val series = write.series ?: return@change
                if (write.deleteSeries) {
                    softDelete(series.id, write.at)
                } else {
                    if (write.restoreSeries) restore(series.id, write.at)
                    upsert(series)
                }
            },
            transactions = data.transactions.change {
                write.restoredTransactionIds.forEach { restore(it, write.at) }
                write.upserts.forEach { upsert(it) }
                write.deletedTransactionIds.forEach { softDelete(it, write.at) }
            },
        )
    }
}
