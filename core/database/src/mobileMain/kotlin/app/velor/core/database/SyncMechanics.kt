package app.velor.core.database

import androidx.room3.deferredTransaction
import androidx.room3.immediateTransaction
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TagEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

class PendingRows(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val series: List<TransactionSeriesEntity>,
    val transactions: List<TransactionEntity>,
    val tags: List<TagEntity> = emptyList(),
) {
    val size get() = accounts.size + categories.size + tags.size + series.size + transactions.size

    override fun toString() =
        "PendingRows(accounts=${accounts.size}, categories=${categories.size}, tags=${tags.size}, " +
            "series=${series.size}, transactions=${transactions.size})"
}

suspend fun VelorDatabase.readPending(limit: Int, skip: Set<String> = emptySet()): PendingRows = useReaderConnection {
    val skipped = skip.toList()
    it.deferredTransaction {
        var left = limit.coerceAtLeast(0)
        val categories = if (left > 0) categoryDao().findPendingExcept(left, skipped) else emptyList()
        left -= categories.size
        val tags = if (left > 0) tagDao().findPendingExcept(left, skipped) else emptyList()
        left -= tags.size
        val accounts = if (left > 0) accountDao().findPendingExcept(left, skipped) else emptyList()
        left -= accounts.size
        val series = if (left > 0) transactionSeriesDao().findPendingExcept(left, skipped) else emptyList()
        left -= series.size
        val transactions = if (left > 0) transactionDao().findPendingExcept(left, skipped) else emptyList()
        PendingRows(accounts, categories, series, transactions, tags)
    }
}

/**
 * A sent row the server answered: [seen] is the `pending_seq` it had when it was read for sending. [deletedAt] is set
 * when the server holds the row as deleted and the deletion is to be applied.
 */
class SentRow(val id: String, val seen: Long, val version: Long, val deletedAt: Long? = null)

class CursorMove(val from: String, val to: String)

class SentRows(
    val accounts: List<SentRow> = emptyList(),
    val categories: List<SentRow> = emptyList(),
    val series: List<SentRow> = emptyList(),
    val transactions: List<SentRow> = emptyList(),
    val tags: List<SentRow> = emptyList(),
)

suspend fun VelorDatabase.confirmSent(rows: SentRows, cursor: CursorMove? = null): Int = useWriterConnection {
    it.immediateTransaction {
        val accounts = rows.accounts.count { row ->
            accountDao().confirmSent(row.id, row.seen, row.version, row.deletedAt)
        }
        val categories = rows.categories.count { row ->
            categoryDao().confirmSent(row.id, row.seen, row.version, row.deletedAt)
        }
        val tags = rows.tags.count { row ->
            tagDao().confirmSent(row.id, row.seen, row.version, row.deletedAt)
        }
        val series = rows.series.count { row ->
            transactionSeriesDao().confirmSent(row.id, row.seen, row.version, row.deletedAt)
        }
        val transactions = rows.transactions.count { row ->
            transactionDao().confirmSent(row.id, row.seen, row.version, row.deletedAt)
        }
        if (cursor != null && syncStateDao().find()?.cursor == cursor.from) syncStateDao().saveCursor(cursor.to)
        accounts + categories + tags + series + transactions
    }
}

class ServerChange<out R>(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val series: List<TransactionSeriesEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val cursor: String? = null,
    val result: R,
    val tags: List<TagEntity> = emptyList(),
)

class RowIds(
    val accounts: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val series: Set<String> = emptySet(),
    val transactions: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
)

private const val ID_CHUNK = 500

private suspend fun <E> Set<String>.findChunked(find: suspend (List<String>) -> List<E>): List<E> =
    chunked(ID_CHUNK).flatMap { find(it) }

private suspend fun VelorDatabase.readByIds(ids: RowIds) = DatabaseSnapshot(
    accounts = ids.accounts.findChunked { accountDao().findByIds(it) },
    categories = ids.categories.findChunked { categoryDao().findByIds(it) },
    series = ids.series.findChunked { transactionSeriesDao().findByIds(it) },
    transactions = ids.transactions.findChunked { transactionDao().findByIds(it) },
    tags = ids.tags.findChunked { tagDao().findByIds(it) },
)

suspend fun <R> VelorDatabase.applyServerChange(ids: RowIds, decide: (DatabaseSnapshot) -> ServerChange<R>): R =
    useWriterConnection {
        it.immediateTransaction {
            val change = decide(readByIds(ids))
            change.categories.forEach { row -> categoryDao().upsertFromServer(row) }
            change.tags.forEach { row -> tagDao().upsertFromServer(row) }
            change.accounts.forEach { row -> accountDao().upsertFromServer(row) }
            change.series.forEach { row -> transactionSeriesDao().upsertFromServer(row) }
            change.transactions.forEach { row -> transactionDao().upsertFromServer(row) }
            change.cursor?.let { cursor -> syncStateDao().saveCursor(cursor) }
            change.result
        }
    }
