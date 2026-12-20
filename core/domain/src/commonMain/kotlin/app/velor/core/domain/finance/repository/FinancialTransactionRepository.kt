package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.FinancialTransaction
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** All reads return only transactions not deleted. */
interface FinancialTransactionRepository {

    fun observeAll(): Flow<List<FinancialTransaction>>

    /** Transactions of the account, as origin or as transfer destination. */
    suspend fun getByAccount(accountId: String): List<FinancialTransaction>

    suspend fun get(id: String): FinancialTransaction?

    /**
     * The account of the most recently created entry whose account is in [among], skipping balance adjustments and
     * entries that belong to a series. Null when there is none.
     */
    suspend fun lastUsedAccountId(among: Set<String>): String?

    suspend fun getBySeries(seriesId: String): List<FinancialTransaction>

    suspend fun hasTransactions(accountId: String): Boolean

    suspend fun countByCategory(categoryId: String): Int

    /** Whether a stored transaction of the account, as origin or destination, cannot be read and is left out. */
    suspend fun hasUnreadable(accountId: String): Boolean = false

    /** Whether a stored transaction of the series cannot be read and is left out. */
    suspend fun hasUnreadableInSeries(seriesId: String): Boolean = false

    /** Writes the row but keeps it deleted if it was: only [restore] brings a deleted one back. */
    suspend fun upsert(transaction: FinancialTransaction)

    suspend fun delete(id: String, deletedAt: Instant)

    /** Brings a deleted transaction back as it was stored; does nothing if it is not deleted. */
    suspend fun restore(id: String, restoredAt: Instant)
}
