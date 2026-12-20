package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.useOwned
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.readable
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.DatabaseSnapshot
import app.velor.core.database.ImportChange
import app.velor.core.database.RowChange
import app.velor.core.database.VelorDatabase
import app.velor.core.database.importInTransaction
import app.velor.core.database.readSnapshot
import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportRow
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.exchange.StoredRecord
import app.velor.core.domain.finance.repository.FinanceDataRepository
import kotlin.time.Instant

internal class FinanceDataRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : FinanceDataRepository {

    override suspend fun readSnapshot(): FinanceSnapshot =
        databases.useOwned { userId, db -> db.readSnapshot().toDomain(StorageOwner(userId)) }

    override suspend fun <R> importData(owner: StorageOwner, decide: (FinanceSnapshot) -> ImportDecision<R>): R? =
        databases.useOwned { userId, db ->
            if (StorageOwner(userId) != owner) return@useOwned null
            db.importInTransaction { snapshot ->
                val decision = decide(snapshot.toDomain(owner))
                val writes = decision.writes
                ImportChange(
                    accounts = writes.accounts.map { it.toChange { account -> account.toEntity() } },
                    categories = writes.categories.map { it.toChange { category -> category.toEntity() } },
                    series = writes.series.map { it.toChange { series -> series.toEntity() } },
                    transactions = writes.transactions.map { it.toChange { transaction -> transaction.toEntity() } },
                    at = writes.at.toEpochMilliseconds(),
                    result = decision.result,
                )
            }
        }
}

private inline fun <T, E> ImportRow<T>.toChange(entity: (T) -> E) =
    RowChange(entity(value), restore, deletedAt?.toEpochMilliseconds())

private fun DatabaseSnapshot.toDomain(owner: StorageOwner): FinanceSnapshot {
    val readableAccounts = accounts.readable("accounts") { StoredRecord(it.toDomain(), it.deletedAt.toInstant()) }
    val readableCategories = categories.readable("categories") { StoredRecord(it.toDomain(), it.deletedAt.toInstant()) }
    val readableSeries = series.readable("series") { StoredRecord(it.toDomain(), it.deletedAt.toInstant()) }
    val readableTransactions = transactions.readable("transactions") {
        StoredRecord(it.toDomain(), it.deletedAt.toInstant())
    }
    return FinanceSnapshot(
        accounts = readableAccounts.rows,
        categories = readableCategories.rows,
        series = readableSeries.rows,
        transactions = readableTransactions.rows,
        owner = owner,
        unreadRecords = listOf(readableAccounts, readableCategories, readableSeries, readableTransactions)
            .sumOf { it.errorTypes.size },
    )
}

private fun Long?.toInstant() = this?.let(Instant::fromEpochMilliseconds)
