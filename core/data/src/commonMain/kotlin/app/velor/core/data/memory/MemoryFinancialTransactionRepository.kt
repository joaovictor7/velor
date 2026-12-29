package app.velor.core.data.memory

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class MemoryFinancialTransactionRepository(
    private val storage: MemoryFinanceStorage,
) : FinancialTransactionRepository {

    override fun observeAll(): Flow<List<FinancialTransaction>> =
        storage.observe { it.transactions }.map { it.live }

    override suspend fun getByAccount(accountId: String): List<FinancialTransaction> =
        live { filter { it.accountId == accountId || it.counterAccountId == accountId } }

    override suspend fun get(id: String): FinancialTransaction? = storage.read { it.transactions.get(id) }

    override suspend fun lastUsedAccountId(among: Set<String>): String? = if (among.isEmpty()) {
        null
    } else {
        live {
            filter { it.type != TransactionType.ADJUSTMENT && it.seriesId == null && it.accountId in among }
                .maxWithOrNull(compareBy<FinancialTransaction> { it.createdAt }.thenBy { it.id })
                ?.accountId
        }
    }

    override suspend fun getBySeries(seriesId: String): List<FinancialTransaction> =
        live { filter { it.seriesId == seriesId } }

    override suspend fun hasTransactions(accountId: String): Boolean =
        live { any { it.accountId == accountId || it.counterAccountId == accountId } }

    override suspend fun countByCategory(categoryId: String): Int = live { count { it.categoryId == categoryId } }

    override suspend fun countByTag(tagId: String): Int = live { count { tagId in it.tagIds } }

    override suspend fun upsert(transaction: FinancialTransaction) = write { upsert(transaction) }

    override suspend fun delete(id: String, deletedAt: Instant) = write { softDelete(id, deletedAt) }

    override suspend fun restore(id: String, restoredAt: Instant) = write { restore(id, restoredAt) }

    private suspend fun <R> live(query: List<FinancialTransaction>.() -> R): R =
        storage.read { it.transactions.live.query() }

    private suspend fun write(change: MemoryTableDraft<FinancialTransaction>.() -> Unit) =
        storage.write { it.copy(transactions = it.transactions.change(change)) }
}
