package app.velor.core.database

import androidx.room3.deferredTransaction
import androidx.room3.immediateTransaction
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

/** Rows with a local change not yet sent, deleted ones included. */
class PendingRows(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val series: List<TransactionSeriesEntity>,
    val transactions: List<TransactionEntity>,
) {
    val size get() = accounts.size + categories.size + series.size + transactions.size

    override fun toString() =
        "PendingRows(accounts=${accounts.size}, categories=${categories.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

/**
 * Reads at most [limit] pending rows with an id outside [skip] in one read transaction, in dependency order:
 * categories, then accounts, then series, then transactions. A later table only has rows in the result when no earlier
 * table has pending rows left (outside [skip]).
 */
suspend fun VelorDatabase.readPending(limit: Int, skip: Set<String> = emptySet()): PendingRows = useReaderConnection {
    val skipped = skip.toList()
    it.deferredTransaction {
        var left = limit.coerceAtLeast(0)
        val categories = if (left > 0) categoryDao().findPendingExcept(left, skipped) else emptyList()
        left -= categories.size
        val accounts = if (left > 0) accountDao().findPendingExcept(left, skipped) else emptyList()
        left -= accounts.size
        val series = if (left > 0) transactionSeriesDao().findPendingExcept(left, skipped) else emptyList()
        left -= series.size
        val transactions = if (left > 0) transactionDao().findPendingExcept(left, skipped) else emptyList()
        PendingRows(accounts, categories, series, transactions)
    }
}

/** A row the server accepted: [seen] is the `pending_seq` it had when it was read for sending. */
class SentRow(val id: String, val seen: Long, val version: Long)

class SentRows(
    val accounts: List<SentRow> = emptyList(),
    val categories: List<SentRow> = emptyList(),
    val series: List<SentRow> = emptyList(),
    val transactions: List<SentRow> = emptyList(),
)

/**
 * In one write transaction, records the `version` of each sent row and clears the pending mark of the ones that did not
 * change since they were read. Returns how many marks were cleared.
 */
suspend fun VelorDatabase.confirmSent(rows: SentRows): Int = useWriterConnection {
    it.immediateTransaction {
        rows.accounts.count { row -> accountDao().confirmSent(row.id, row.seen, row.version) } +
            rows.categories.count { row -> categoryDao().confirmSent(row.id, row.seen, row.version) } +
            rows.series.count { row -> transactionSeriesDao().confirmSent(row.id, row.seen, row.version) } +
            rows.transactions.count { row -> transactionDao().confirmSent(row.id, row.seen, row.version) }
    }
}

/**
 * What one batch from the server writes: rows are stored as they came, `version` and `deleted_at` included, and none is
 * marked pending. [cursor], when not null, is saved in the same transaction.
 */
class ServerChange<out R>(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val series: List<TransactionSeriesEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val cursor: String? = null,
    val result: R,
)

class RowIds(
    val accounts: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val series: Set<String> = emptySet(),
    val transactions: Set<String> = emptySet(),
)

private const val ID_CHUNK = 500

private suspend fun <E> Set<String>.findChunked(find: suspend (List<String>) -> List<E>): List<E> =
    chunked(ID_CHUNK).flatMap { find(it) }

private suspend fun VelorDatabase.readByIds(ids: RowIds) = DatabaseSnapshot(
    accounts = ids.accounts.findChunked { accountDao().findByIds(it) },
    categories = ids.categories.findChunked { categoryDao().findByIds(it) },
    series = ids.series.findChunked { transactionSeriesDao().findByIds(it) },
    transactions = ids.transactions.findChunked { transactionDao().findByIds(it) },
)

/**
 * In one write transaction: reads the rows with the given [ids], asks [decide] (pure) what to write and writes it, with
 * the cursor. A failure in any write keeps none. Returns the result of [decide].
 */
suspend fun <R> VelorDatabase.applyServerChange(ids: RowIds, decide: (DatabaseSnapshot) -> ServerChange<R>): R =
    useWriterConnection {
        it.immediateTransaction {
            val change = decide(readByIds(ids))
            change.categories.forEach { row -> categoryDao().upsertFromServer(row) }
            change.accounts.forEach { row -> accountDao().upsertFromServer(row) }
            change.series.forEach { row -> transactionSeriesDao().upsertFromServer(row) }
            change.transactions.forEach { row -> transactionDao().upsertFromServer(row) }
            change.cursor?.let { cursor -> syncStateDao().saveCursor(cursor) }
            change.result
        }
    }
