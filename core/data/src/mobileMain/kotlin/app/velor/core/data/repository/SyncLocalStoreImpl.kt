package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.database.useOwned
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.CursorMove
import app.velor.core.database.DatabaseSnapshot
import app.velor.core.database.RowIds
import app.velor.core.database.ServerChange
import app.velor.core.database.VelorDatabase
import app.velor.core.database.applyServerChange
import app.velor.core.database.confirmSent
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.SyncStateEntity
import app.velor.core.database.entity.TagEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import app.velor.core.database.readPending
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.PendingBatch
import app.velor.core.domain.finance.sync.PendingIds
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncRecord
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.sync.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import app.velor.core.database.SentRow as SentEntityRow
import app.velor.core.database.SentRows as SentEntityRows
import kotlin.time.Instant

internal class SyncLocalStoreImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
    private val seriesRepository: TransactionSeriesRepository,
) : SyncLocalStore {

    override suspend fun owner(): StorageOwner = databases.useOwned { userId, _ -> StorageOwner(userId) }

    override suspend fun readPending(limit: Int, skip: Set<String>): PendingBatch = databases.use { db ->
        val pending = db.readPending(limit, skip)
        PendingBatch(
            categories = pending.categories.map { it.toSync() },
            tags = pending.tags.map { it.toSync() },
            accounts = pending.accounts.map { it.toSync() },
            series = pending.series.map { it.toSync() },
            transactions = pending.transactions.map { it.toSync() },
        )
    }

    override fun observePendingCount(): Flow<Int> = databases.observe { db ->
        combine(
            db.categoryDao().observePendingCount(),
            db.accountDao().observePendingCount(),
            db.transactionSeriesDao().observePendingCount(),
            db.transactionDao().observePendingCount(),
            db.tagDao().observePendingCount(),
        ) { categories, accounts, series, transactions, tags ->
            categories + accounts + series + transactions + tags
        }.distinctUntilChanged()
    }

    override fun observePendingIds(): Flow<PendingIds> = databases.observe { db ->
        combine(
            db.categoryDao().observePendingIds(),
            db.accountDao().observePendingIds(),
            db.transactionDao().observePendingIds(),
            db.tagDao().observePendingIds(),
        ) { categories, accounts, transactions, tags ->
            PendingIds(categories.toSet(), accounts.toSet(), transactions.toSet(), tags.toSet())
        }.distinctUntilChanged()
    }

    override fun observePendingStamp(): Flow<Long> = databases.observe { db ->
        combine(
            db.categoryDao().observePendingStamp(),
            db.accountDao().observePendingStamp(),
            db.transactionSeriesDao().observePendingStamp(),
            db.transactionDao().observePendingStamp(),
            db.tagDao().observePendingStamp(),
        ) { categories, accounts, series, transactions, tags ->
            categories + accounts + series + transactions + tags
        }.distinctUntilChanged()
    }

    override suspend fun confirmSent(owner: StorageOwner, rows: SentRows, cursor: CursorAdvance?): Int? =
        seriesRepository.exclusively {
            databases.useOwned { userId, db ->
                if (StorageOwner(userId) != owner) return@useOwned null
                db.confirmSent(
                    SentEntityRows(
                        accounts = rows.accounts.map { it.toEntityRow() },
                        categories = rows.categories.map { it.toEntityRow() },
                        series = rows.series.map { it.toEntityRow() },
                        transactions = rows.transactions.map { it.toEntityRow() },
                        tags = rows.tags.map { it.toEntityRow() },
                    ),
                    cursor?.let { CursorMove(it.from, it.to) },
                )
            }
        }

    override suspend fun <R> applyFromServer(
        owner: StorageOwner,
        ids: SyncIds,
        decide: (SyncSnapshot) -> ServerDecision<R>,
    ): R? = seriesRepository.exclusively {
            databases.useOwned { userId, db ->
                if (StorageOwner(userId) != owner) return@useOwned null
                val rowIds = RowIds(ids.accounts, ids.categories, ids.series, ids.transactions, ids.tags)
                db.applyServerChange(rowIds) { snapshot ->
                    val decision = decide(snapshot.toSync())
                    val writes = decision.writes
                    ServerChange(
                        accounts = writes.accounts.map { it.toAccountEntity() },
                        categories = writes.categories.map { it.toCategoryEntity() },
                        series = writes.series.map { it.toSeriesEntity() },
                        transactions = writes.transactions.map { it.toTransactionEntity() },
                        cursor = writes.cursor,
                        result = decision.result,
                        tags = writes.tags.map { it.toTagEntity() },
                    )
                }
            }
        }

    override suspend fun hasRecords(): Boolean = databases.use { db -> db.syncStateDao().hasRecords() }

    override suspend fun readState(): SyncState = databases.use { db -> db.syncStateDao().find().toDomain() }

    override fun observeState(): Flow<SyncState> =
        databases.observe { db -> db.syncStateDao().observe().map { it.toDomain() } }

    override suspend fun recordSuccess(owner: StorageOwner, at: Instant): Boolean =
        databases.useOwned { userId, db ->
            if (StorageOwner(userId) != owner) return@useOwned false
            db.syncStateDao().recordSuccess(at.toEpochMilliseconds())
            true
        }

    override suspend fun recordFailure(owner: StorageOwner, at: Instant, code: String): Boolean =
        databases.useOwned { userId, db ->
            if (StorageOwner(userId) != owner) return@useOwned false
            db.syncStateDao().recordFailure(at.toEpochMilliseconds(), code.take(MAX_ERROR_CODE_LENGTH))
            true
        }
}

private fun Long?.toInstant() = this?.let(Instant::fromEpochMilliseconds)

private fun AccountEntity.toSync() = SyncRecord(toDomain(), deletedAt.toInstant(), version, pendingSeq)

private fun CategoryEntity.toSync() = SyncRecord(toDomain(), deletedAt.toInstant(), version, pendingSeq)

private fun TransactionSeriesEntity.toSync() = SyncRecord(toDomain(), deletedAt.toInstant(), version, pendingSeq)

private fun TransactionEntity.toSync() = SyncRecord(toDomain(), deletedAt.toInstant(), version, pendingSeq)

private fun TagEntity.toSync() = SyncRecord(toDomain(), deletedAt.toInstant(), version, pendingSeq)

private fun DatabaseSnapshot.toSync() = SyncSnapshot(
    categories = categories.map { it.toSync() },
    accounts = accounts.map { it.toSync() },
    series = series.map { it.toSync() },
    transactions = transactions.map { it.toSync() },
    tags = tags.map { it.toSync() },
)

private fun ServerRecord<FinancialAccount>.toAccountEntity() = value.toEntity()
    .copy(deletedAt = deletedAt?.toEpochMilliseconds(), version = version)

private fun ServerRecord<Category>.toCategoryEntity() = value.toEntity()
    .copy(deletedAt = deletedAt?.toEpochMilliseconds(), version = version)

private fun ServerRecord<TransactionSeries>.toSeriesEntity() = value.toEntity()
    .copy(deletedAt = deletedAt?.toEpochMilliseconds(), version = version)

private fun ServerRecord<FinancialTransaction>.toTransactionEntity() = value.toEntity()
    .copy(deletedAt = deletedAt?.toEpochMilliseconds(), version = version)

private fun ServerRecord<Tag>.toTagEntity() = value.toEntity()
    .copy(deletedAt = deletedAt?.toEpochMilliseconds(), version = version)

private fun SentRow.toEntityRow() = SentEntityRow(id, pendingChange, version, deletedAt?.toEpochMilliseconds())

private fun SyncStateEntity?.toDomain() = if (this == null) {
    SyncState()
} else {
    SyncState(
        cursor = cursor,
        lastSuccessAt = lastSuccessAt.toInstant(),
        lastAttemptAt = lastAttemptAt.toInstant(),
        lastErrorCode = lastError,
    )
}
