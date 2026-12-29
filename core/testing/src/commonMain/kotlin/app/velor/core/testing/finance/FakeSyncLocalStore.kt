package app.velor.core.testing.finance

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.PendingBatch
import app.velor.core.domain.finance.sync.PendingIds
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncRecord
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.sync.SyncState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlin.time.Instant

/**
 * In-memory [SyncLocalStore] with the semantics of the real one: local writes mark the row pending, server writes do
 * not, and every write is refused for another owner. Tests change the signed-in user with [userId].
 */
class FakeSyncLocalStore(var userId: String = "user-1") : SyncLocalStore {

    class Row<T>(var value: T, var deletedAt: Instant?, var version: Long, var pending: Long)

    inner class Table<T>(private val idOf: (T) -> String) {
        val rows = linkedMapOf<String, Row<T>>()

        operator fun get(id: String) = rows[id]

        fun save(value: T) {
            val row = rows[idOf(value)]
            if (row == null) rows[idOf(value)] = Row(value, null, 0, 1) else {
                row.value = value
                row.pending++
            }
        }

        fun seed(value: T, version: Long, deletedAt: Instant? = null) {
            rows[idOf(value)] = Row(value, deletedAt, version, 0)
        }

        fun delete(id: String, at: Instant) {
            rows[id]?.takeIf { it.deletedAt == null }?.let {
                it.deletedAt = at
                it.pending++
            }
        }

        fun restore(id: String) {
            rows[id]?.takeIf { it.deletedAt != null }?.let {
                it.deletedAt = null
                it.pending++
            }
        }

        internal fun pending(skip: Set<String>) = rows.entries
            .filter { (id, row) -> row.pending > 0 && id !in skip }
            .map { it.value.toRecord() }

        internal fun records(ids: Set<String>) = rows.filterKeys { it in ids }
            .values.map { it.toRecord() }

        internal fun confirm(sent: List<SentRow>) = sent.count { row ->
            val stored = rows[row.id] ?: return@count false
            val unchanged = stored.pending == row.pendingChange
            if (row.deletedAt == null || unchanged) stored.version = maxOf(stored.version, row.version)
            if (unchanged) {
                stored.pending = 0
                row.deletedAt?.let { stored.deletedAt = stored.deletedAt ?: it }
            }
            unchanged
        }

        internal fun write(id: String, value: T, deletedAt: Instant?, version: Long) {
            rows[id] = Row(value, deletedAt, version, 0)
        }

        private fun Row<T>.toRecord() = SyncRecord(value, deletedAt, version, pending)
    }

    val categories = Table<Category> { it.id }
    val tags = Table<Tag> { it.id }
    val accounts = Table<FinancialAccount> { it.id }
    val series = Table<TransactionSeries> { it.id }
    val transactions = Table<FinancialTransaction> { it.id }

    var unavailable = false
    var failApplyFromServer = false
    private var cursor: String? = null
    private val stateFlow = MutableStateFlow(SyncState())

    private val tables get() = listOf(categories, tags, accounts, series, transactions)

    val pendingCount get() = tables.sumOf { it.pending(emptySet()).size }

    private val pendingStamp
        get() = tables.sumOf { it.rows.values.sumOf { row -> row.pending } }

    override suspend fun owner(): StorageOwner {
        if (unavailable) throw FinanceStorageUnavailableException(FinanceStorageState.Opening)
        return StorageOwner(userId)
    }

    override suspend fun readPending(limit: Int, skip: Set<String>): PendingBatch {
        var left = limit
        val cats = categories.pending(skip).take(left).also { left -= it.size }
        val tgs = tags.pending(skip).take(left).also { left -= it.size }
        val accs = accounts.pending(skip).take(left).also { left -= it.size }
        val ser = series.pending(skip).take(left).also { left -= it.size }
        val trs = transactions.pending(skip).take(left)
        return PendingBatch(cats, accs, ser, trs, tgs)
    }

    override fun observePendingCount(): Flow<Int> = flow { emit(pendingCount) }

    override fun observePendingIds(): Flow<PendingIds> = flow {
        emit(
            PendingIds(
                categories = pendingIdsOf(categories),
                accounts = pendingIdsOf(accounts),
                transactions = pendingIdsOf(transactions),
                tags = pendingIdsOf(tags),
            ),
        )
    }

    private fun pendingIdsOf(table: Table<*>) = table.rows.filterValues { it.pending > 0 }.keys.toSet()

    override fun observePendingStamp(): Flow<Long> = flow { emit(pendingStamp) }

    override suspend fun confirmSent(owner: StorageOwner, rows: SentRows, cursor: CursorAdvance?): Int? {
        if (StorageOwner(userId) != owner) return null
        val cleared = categories.confirm(rows.categories) + tags.confirm(rows.tags) +
            accounts.confirm(rows.accounts) + series.confirm(rows.series) + transactions.confirm(rows.transactions)
        if (cursor != null && this.cursor == cursor.from) saveCursor(cursor.to)
        return cleared
    }

    fun saveCursor(value: String) {
        cursor = value
        stateFlow.value = stateFlow.value.copy(cursor = value)
    }

    override suspend fun <R> applyFromServer(
        owner: StorageOwner,
        ids: SyncIds,
        decide: (SyncSnapshot) -> ServerDecision<R>,
    ): R? {
        if (failApplyFromServer) throw FinanceStorageUnavailableException(FinanceStorageState.Opening)
        if (StorageOwner(userId) != owner) return null
        val snapshot = SyncSnapshot(
            categories = categories.records(ids.categories),
            accounts = accounts.records(ids.accounts),
            series = series.records(ids.series),
            transactions = transactions.records(ids.transactions),
            tags = tags.records(ids.tags),
        )
        val decision = decide(snapshot)
        val writes = decision.writes
        writes.categories.forEach { categories.write(it.value.id, it.value, it.deletedAt, it.version) }
        writes.tags.forEach { tags.write(it.value.id, it.value, it.deletedAt, it.version) }
        writes.accounts.forEach { accounts.write(it.value.id, it.value, it.deletedAt, it.version) }
        writes.series.forEach { series.write(it.value.id, it.value, it.deletedAt, it.version) }
        writes.transactions.forEach { transactions.write(it.value.id, it.value, it.deletedAt, it.version) }
        writes.cursor?.let(::saveCursor)
        return decision.result
    }

    override suspend fun hasRecords(): Boolean {
        if (unavailable) throw FinanceStorageUnavailableException(FinanceStorageState.Opening)
        return accounts.rows.values.any { it.deletedAt == null } ||
            transactions.rows.values.any { it.deletedAt == null }
    }

    override suspend fun readState(): SyncState = stateFlow.value

    override fun observeState(): Flow<SyncState> = stateFlow

    override suspend fun recordSuccess(owner: StorageOwner, at: Instant): Boolean {
        if (StorageOwner(userId) != owner) return false
        stateFlow.value = stateFlow.value.copy(lastSuccessAt = at, lastAttemptAt = at, lastErrorCode = null)
        return true
    }

    override suspend fun recordFailure(owner: StorageOwner, at: Instant, code: String): Boolean {
        if (StorageOwner(userId) != owner) return false
        stateFlow.value = stateFlow.value.copy(lastAttemptAt = at, lastErrorCode = code)
        return true
    }
}
