package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.readableOrNull
import app.velor.core.data.mapper.readableOrSkipped
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.SeriesChange
import app.velor.core.database.VelorDatabase
import app.velor.core.database.applySeriesChange
import app.velor.core.database.completeMonthlyOccurrences
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.YearMonth

internal class TransactionSeriesRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : TransactionSeriesRepository {
    private val lock = Mutex()

    override fun observeAll(): Flow<List<TransactionSeries>> =
        databases.observe { db ->
            db.transactionSeriesDao().observeAll().map { list -> list.readableOrSkipped { it.toDomain() } }
        }

    override suspend fun get(id: String): TransactionSeries? =
        databases.use { db -> db.transactionSeriesDao().get(id).readableOrNull { it.toDomain() } }

    override suspend fun completeMonthly(
        missingFor: (series: TransactionSeries, existingMonths: Set<YearMonth>) -> List<FinancialTransaction>,
    ) {
        lock.withLock {
            databases.use { db ->
                db.completeMonthlyOccurrences { series, months ->
                    val readable = months.mapNotNullTo(HashSet()) { runCatching { YearMonth.parse(it) }.getOrNull() }
                    listOf(series).readableOrSkipped { it.toDomain() }
                        .flatMap { domain -> missingFor(domain, readable) }
                        .map { it.toEntity() }
                }
            }
        }
    }

    override suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { block() }

    override suspend fun apply(write: SeriesWrite) = databases.use { db ->
        db.applySeriesChange(
            SeriesChange(
                series = write.series?.toEntity(),
                deleteSeries = write.deleteSeries,
                restoreSeries = write.restoreSeries,
                upserts = write.upserts.map { it.toEntity() },
                deletedTransactionIds = write.deletedTransactionIds,
                restoredTransactionIds = write.restoredTransactionIds,
                at = write.at.toEpochMilliseconds(),
            ),
        )
    }
}
