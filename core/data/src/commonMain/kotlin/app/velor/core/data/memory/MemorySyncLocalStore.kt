package app.velor.core.data.memory

import app.velor.core.data.repository.MAX_ERROR_CODE_LENGTH
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.PendingBatch
import app.velor.core.domain.finance.sync.PendingIds
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.ServerWrites
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.sync.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

// Writes compare the owner by identity: the same user signing in again is another session, with other data.
internal class MemorySyncLocalStore(
    private val storage: MemoryFinanceStorage,
    private val seriesRepository: TransactionSeriesRepository,
) : SyncLocalStore {

    override suspend fun owner(): StorageOwner = storage.read { it.owner() }

    override suspend fun readPending(limit: Int, skip: Set<String>): PendingBatch = storage.read { data ->
        val categories = data.categories.pending(limit, skip)
        val tags = data.tags.pending(limit - categories.size, skip)
        val accounts = data.accounts.pending(limit - categories.size - tags.size, skip)
        val series = data.series.pending(limit - categories.size - tags.size - accounts.size, skip)
        val transactions =
            data.transactions.pending(limit - categories.size - tags.size - accounts.size - series.size, skip)
        PendingBatch(
            categories = categories.map { it.toSyncRecord() },
            tags = tags.map { it.toSyncRecord() },
            accounts = accounts.map { it.toSyncRecord() },
            series = series.map { it.toSyncRecord() },
            transactions = transactions.map { it.toSyncRecord() },
        )
    }

    override fun observePendingCount(): Flow<Int> = storage.observe {
        it.categories.pendingCount + it.tags.pendingCount + it.accounts.pendingCount + it.series.pendingCount +
            it.transactions.pendingCount
    }

    override fun observePendingIds(): Flow<PendingIds> =
        storage.observe { listOf(it.categories, it.accounts, it.transactions, it.tags) }
            .map { (categories, accounts, transactions, tags) ->
                PendingIds(categories.pendingIds, accounts.pendingIds, transactions.pendingIds, tags.pendingIds)
            }

    override fun observePendingStamp(): Flow<Long> = storage.observe {
        it.categories.pendingStamp + it.tags.pendingStamp + it.accounts.pendingStamp + it.series.pendingStamp +
            it.transactions.pendingStamp
    }

    override suspend fun confirmSent(owner: StorageOwner, rows: SentRows, cursor: CursorAdvance?): Int? =
        seriesRepository.exclusively {
            storage.update { data ->
                if (data.owner() !== owner) {
                    data to null
                } else {
                    var cleared = 0
                    fun <T> MemoryTable<T>.confirmed(sent: List<SentRow>) =
                        change { cleared += sent.count { confirm(it) } }
                    val next = data.copy(
                        categories = data.categories.confirmed(rows.categories),
                        tags = data.tags.confirmed(rows.tags),
                        accounts = data.accounts.confirmed(rows.accounts),
                        series = data.series.confirmed(rows.series),
                        transactions = data.transactions.confirmed(rows.transactions),
                        sync = if (cursor != null && data.sync.cursor == cursor.from) {
                            data.sync.copy(cursor = cursor.to)
                        } else {
                            data.sync
                        },
                    )
                    next to cleared
                }
            }
        }

    override suspend fun <R> applyFromServer(
        owner: StorageOwner,
        ids: SyncIds,
        decide: (SyncSnapshot) -> ServerDecision<R>,
    ): R? = seriesRepository.exclusively {
        storage.update { data ->
            if (data.owner() !== owner) {
                data to null
            } else {
                val decision = decide(data.snapshotOf(ids))
                data.written(decision.writes) to decision.result
            }
        }
    }

    override suspend fun hasRecords(): Boolean =
        storage.read { it.accounts.live.isNotEmpty() || it.transactions.live.isNotEmpty() }

    override suspend fun readState(): SyncState = storage.read { it.sync }

    override fun observeState(): Flow<SyncState> = storage.observe { it.sync }

    override suspend fun recordSuccess(owner: StorageOwner, at: Instant): Boolean = record(owner) {
        val time = at.toStoredPrecision()
        it.copy(lastSuccessAt = time, lastAttemptAt = time, lastErrorCode = null)
    }

    override suspend fun recordFailure(owner: StorageOwner, at: Instant, code: String): Boolean = record(owner) {
        it.copy(lastAttemptAt = at.toStoredPrecision(), lastErrorCode = code.take(MAX_ERROR_CODE_LENGTH))
    }

    private suspend fun record(owner: StorageOwner, change: (SyncState) -> SyncState): Boolean =
        storage.update { data ->
            if (data.owner() !== owner) data to false else data.copy(sync = change(data.sync)) to true
        }

    private fun MemoryData.snapshotOf(ids: SyncIds) = SyncSnapshot(
        categories = ids.categories.mapNotNull { categories.find(it)?.toSyncRecord() },
        tags = ids.tags.mapNotNull { tags.find(it)?.toSyncRecord() },
        accounts = ids.accounts.mapNotNull { accounts.find(it)?.toSyncRecord() },
        series = ids.series.mapNotNull { series.find(it)?.toSyncRecord() },
        transactions = ids.transactions.mapNotNull { transactions.find(it)?.toSyncRecord() },
    )

    private fun MemoryData.written(writes: ServerWrites) = copy(
        categories = categories.written(writes.categories),
        tags = tags.written(writes.tags),
        accounts = accounts.written(writes.accounts),
        series = series.written(writes.series),
        transactions = transactions.written(writes.transactions),
        sync = writes.cursor?.let { sync.copy(cursor = it) } ?: sync,
    )

    private fun <T> MemoryTable<T>.written(records: List<ServerRecord<T>>) =
        change { records.forEach { writeFromServer(it.value, it.deletedAt, it.version) } }
}
