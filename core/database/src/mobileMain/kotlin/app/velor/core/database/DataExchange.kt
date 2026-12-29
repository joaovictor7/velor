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

class DatabaseSnapshot(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val series: List<TransactionSeriesEntity>,
    val transactions: List<TransactionEntity>,
    val tags: List<TagEntity> = emptyList(),
) {
    override fun toString() =
        "DatabaseSnapshot(accounts=${accounts.size}, categories=${categories.size}, tags=${tags.size}, " +
            "series=${series.size}, transactions=${transactions.size})"
}

class RowChange<out T>(val entity: T, val restore: Boolean, val deletedAt: Long? = null)

class ImportChange<out R>(
    val accounts: List<RowChange<AccountEntity>>,
    val categories: List<RowChange<CategoryEntity>>,
    val series: List<RowChange<TransactionSeriesEntity>>,
    val transactions: List<RowChange<TransactionEntity>>,
    val at: Long,
    val result: R,
    val tags: List<RowChange<TagEntity>> = emptyList(),
) {
    val isEmpty get() = accounts.isEmpty() && categories.isEmpty() && tags.isEmpty() && series.isEmpty() &&
        transactions.isEmpty()
}

internal suspend fun VelorDatabase.readAll() = DatabaseSnapshot(
    accounts = accountDao().findAll(),
    categories = categoryDao().findAll(),
    series = transactionSeriesDao().findAll(),
    transactions = transactionDao().findAll(),
    tags = tagDao().findAll(),
)

suspend fun VelorDatabase.readSnapshot(): DatabaseSnapshot = useReaderConnection {
    it.deferredTransaction { readAll() }
}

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
                change.tags.forEach { row ->
                    if (row.restore) tagDao().restore(row.entity.id, change.at)
                    tagDao().upsert(row.entity)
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
