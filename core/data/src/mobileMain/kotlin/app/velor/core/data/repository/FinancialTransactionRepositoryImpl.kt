package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.readable
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.readableOrNull
import app.velor.core.data.mapper.readableOrSkipped
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.VelorDatabase
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class FinancialTransactionRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : FinancialTransactionRepository {

    override fun observeAll(): Flow<List<FinancialTransaction>> =
        databases.observe { db -> db.transactionDao().observeAll().toDomain() }

    override suspend fun getByAccount(accountId: String): List<FinancialTransaction> =
        databases.use { db -> db.transactionDao().getByAccount(accountId).readableOrSkipped { it.toDomain() } }

    override suspend fun get(id: String): FinancialTransaction? =
        databases.use { db -> db.transactionDao().get(id).readableOrNull { it.toDomain() } }

    override suspend fun lastUsedAccountId(among: Set<String>): String? =
        if (among.isEmpty()) null else databases.use { it.transactionDao().lastUsedAccountId(among.toList()) }

    override suspend fun getBySeries(seriesId: String): List<FinancialTransaction> =
        databases.use { db -> db.transactionDao().getBySeries(seriesId).readableOrSkipped { it.toDomain() } }

    override suspend fun hasTransactions(accountId: String): Boolean =
        databases.use { it.transactionDao().hasTransactions(accountId) }

    override suspend fun hasUnreadable(accountId: String): Boolean = databases.use { db ->
        db.transactionDao().getByAccount(accountId).readable("transactions") { it.toDomain() }.errorTypes.isNotEmpty()
    }

    override suspend fun hasUnreadableInSeries(seriesId: String): Boolean = databases.use { db ->
        db.transactionDao().getBySeries(seriesId).readable("transactions") { it.toDomain() }.errorTypes.isNotEmpty()
    }

    override suspend fun countByCategory(categoryId: String): Int =
        databases.use { it.transactionDao().countByCategory(categoryId) }

    override suspend fun upsert(transaction: FinancialTransaction) =
        databases.use { it.transactionDao().upsert(transaction.toEntity()) }

    override suspend fun delete(id: String, deletedAt: Instant) =
        databases.use { it.transactionDao().softDelete(id, deletedAt.toEpochMilliseconds()) }

    override suspend fun restore(id: String, restoredAt: Instant) =
        databases.use { it.transactionDao().restore(id, restoredAt.toEpochMilliseconds()) }
}

private fun Flow<List<TransactionEntity>>.toDomain(): Flow<List<FinancialTransaction>> =
    map { list -> list.readableOrSkipped { it.toDomain() } }
