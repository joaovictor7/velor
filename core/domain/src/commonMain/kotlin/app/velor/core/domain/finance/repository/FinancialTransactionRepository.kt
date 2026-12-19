package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.FinancialTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** All reads return only transactions not deleted. */
interface FinancialTransactionRepository {

    fun observeAll(): Flow<List<FinancialTransaction>>

    /** Transactions whose date is within [from]..[to], both inclusive. */
    fun observeBetween(from: LocalDate, to: LocalDate): Flow<List<FinancialTransaction>>

    /** Transactions of the account, as origin or as transfer destination, optionally limited to a date range. */
    fun observeByAccount(
        accountId: String,
        from: LocalDate? = null,
        to: LocalDate? = null,
    ): Flow<List<FinancialTransaction>>

    /** Transactions without a payment date and dated up to [to], including those of earlier months. */
    fun observeUnsettledUpTo(to: LocalDate): Flow<List<FinancialTransaction>>

    suspend fun get(id: String): FinancialTransaction?

    /**
     * The account of the most recently created entry whose account is in [among], skipping balance adjustments and
     * entries that belong to a series. Null when there is none.
     */
    suspend fun lastUsedAccountId(among: Set<String>): String?

    suspend fun getBySeries(seriesId: String): List<FinancialTransaction>

    suspend fun hasTransactions(accountId: String): Boolean

    suspend fun countByCategory(categoryId: String): Int

    /** Writes the row but keeps it deleted if it was: only [restore] brings a deleted one back. */
    suspend fun upsert(transaction: FinancialTransaction)

    /** Writes all transactions in one atomic operation. */
    suspend fun upsertAll(transactions: List<FinancialTransaction>)

    /** Inserts only the transactions whose id does not exist yet, deleted ones included. Atomic. */
    suspend fun insertMissing(transactions: List<FinancialTransaction>)

    suspend fun delete(id: String, deletedAt: Instant)

    /** Brings a deleted transaction back as it was stored; does nothing if it is not deleted. */
    suspend fun restore(id: String, restoredAt: Instant)
}
