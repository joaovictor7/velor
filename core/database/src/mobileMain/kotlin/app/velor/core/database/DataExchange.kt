package app.velor.core.database

import androidx.room3.deferredTransaction
import androidx.room3.immediateTransaction
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

/** Every row of the four tables, deleted ones included. */
class DatabaseSnapshot(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val series: List<TransactionSeriesEntity>,
    val transactions: List<TransactionEntity>,
) {
    override fun toString() =
        "DatabaseSnapshot(accounts=${accounts.size}, categories=${categories.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

/**
 * [restore] clears the deleted mark of the stored row before [entity] is written over it; [deletedAt] marks the row
 * deleted right after it is written.
 */
class RowChange<out T>(val entity: T, val restore: Boolean, val deletedAt: Long? = null)

/** What one import writes: rows keep their stored `version` and, unless restored, their deleted mark. */
class ImportChange<out R>(
    val accounts: List<RowChange<AccountEntity>>,
    val categories: List<RowChange<CategoryEntity>>,
    val series: List<RowChange<TransactionSeriesEntity>>,
    val transactions: List<RowChange<TransactionEntity>>,
    val at: Long,
    val result: R,
) {
    val isEmpty get() = accounts.isEmpty() && categories.isEmpty() && series.isEmpty() && transactions.isEmpty()
}

internal suspend fun VelorDatabase.readAll() = DatabaseSnapshot(
    accounts = accountDao().findAll(),
    categories = categoryDao().findAll(),
    series = transactionSeriesDao().findAll(),
    transactions = transactionDao().findAll(),
)

/** Reads the four tables in one read transaction, so every part comes from the same moment. */
suspend fun VelorDatabase.readSnapshot(): DatabaseSnapshot = useReaderConnection {
    it.deferredTransaction { readAll() }
}

/**
 * In one write transaction: reads every row, asks [decide] (pure) what to write and writes it. A failure in any write
 * keeps none. Nothing is written when the change is empty. Returns the result of [decide].
 */
suspend fun <R> VelorDatabase.importInTransaction(decide: (DatabaseSnapshot) -> ImportChange<R>): R =
    useWriterConnection {
        it.immediateTransaction {
            val change = decide(readAll())
            if (!change.isEmpty) {
                change.accounts.forEach { row ->
                    if (row.restore) accountDao().restore(row.entity.id, change.at)
                    accountDao().upsert(row.entity)
                }
                change.categories.forEach { row ->
                    if (row.restore) categoryDao().restore(row.entity.id, change.at)
                    categoryDao().upsert(row.entity)
                }
                change.series.forEach { row ->
                    if (row.restore) transactionSeriesDao().restore(row.entity.id, change.at)
                    transactionSeriesDao().upsert(row.entity)
                }
                change.transactions.forEach { row ->
                    if (row.restore) transactionDao().restore(row.entity.id, change.at)
                    transactionDao().upsert(row.entity)
                    row.deletedAt?.let { transactionDao().softDelete(row.entity.id, it) }
                }
            }
            change.result
        }
    }
