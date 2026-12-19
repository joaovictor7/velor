package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.SeriesChange
import app.velor.core.database.VelorDatabase
import app.velor.core.database.applySeriesChange
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class TransactionSeriesRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : TransactionSeriesRepository {

    override fun observeAll(): Flow<List<TransactionSeries>> =
        databases.observe { db -> db.transactionSeriesDao().observeAll().map { list -> list.map { it.toDomain() } } }

    override suspend fun get(id: String): TransactionSeries? =
        databases.use { it.transactionSeriesDao().get(id)?.toDomain() }

    override suspend fun getMonthly(): List<TransactionSeries> =
        databases.use { db -> db.transactionSeriesDao().getMonthly().map { it.toDomain() } }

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
