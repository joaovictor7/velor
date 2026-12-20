package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

/** Dates are ISO `yyyy-MM-dd` text, so comparing them as text follows the calendar. Reads skip deleted rows. */
@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions WHERE deleted_at IS NULL ORDER BY date, created_at, id")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE deleted_at IS NULL AND date >= :from AND date <= :to " +
            "ORDER BY date, created_at, id",
    )
    fun observeBetween(from: String, to: String): Flow<List<TransactionEntity>>

    /** As origin or as transfer destination; [from] and [to] are optional and inclusive. */
    @Query(
        "SELECT * FROM transactions WHERE deleted_at IS NULL " +
            "AND (account_id = :accountId OR counter_account_id = :accountId) " +
            "AND (:from IS NULL OR date >= :from) AND (:to IS NULL OR date <= :to) " +
            "ORDER BY date, created_at, id",
    )
    fun observeByAccount(accountId: String, from: String?, to: String?): Flow<List<TransactionEntity>>

    @Query(
        "SELECT * FROM transactions WHERE deleted_at IS NULL AND settled_on IS NULL AND date <= :to " +
            "ORDER BY date, created_at, id",
    )
    fun observeUnsettledUpTo(to: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): TransactionEntity?

    @Query(
        "SELECT account_id FROM transactions WHERE deleted_at IS NULL AND type != 'ADJUSTMENT' " +
            "AND series_id IS NULL AND account_id IN (:among) ORDER BY created_at DESC, id DESC LIMIT 1",
    )
    suspend fun lastUsedAccountId(among: List<String>): String?

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun find(id: String): TransactionEntity?

    @Query(
        "SELECT * FROM transactions WHERE series_id = :seriesId AND deleted_at IS NULL " +
            "ORDER BY date, created_at, id",
    )
    suspend fun getBySeries(seriesId: String): List<TransactionEntity>

    @Query(
        "SELECT series_id AS seriesId, occurrence_month AS month FROM transactions " +
            "WHERE occurrence_month IS NOT NULL AND series_id IN " +
            "(SELECT id FROM transaction_series WHERE kind = 'MONTHLY' AND deleted_at IS NULL)",
    )
    suspend fun monthlyOccurrenceMonths(): List<OccurrenceMonthRow>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM transactions WHERE deleted_at IS NULL " +
            "AND (account_id = :accountId OR counter_account_id = :accountId))",
    )
    suspend fun hasTransactions(accountId: String): Boolean

    /** Includes rows marked as deleted. */
    @Query(
        "SELECT EXISTS(SELECT 1 FROM transactions WHERE account_id = :accountId OR counter_account_id = :accountId)",
    )
    suspend fun hasAnyRecord(accountId: String): Boolean

    @Query("SELECT COUNT(*) FROM transactions WHERE deleted_at IS NULL AND category_id = :categoryId")
    suspend fun countByCategory(categoryId: String): Int

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM transactions ORDER BY created_at, id")
    suspend fun findAll(): List<TransactionEntity>

    /** Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data. */
    @Upsert
    suspend fun rawUpsert(entity: TransactionEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id. */
    @Transaction
    suspend fun upsert(entity: TransactionEntity) {
        val stored = find(entity.id)
        rawUpsert(if (stored == null) entity else entity.copy(version = stored.version, deletedAt = stored.deletedAt))
    }

    @Transaction
    suspend fun upsertAll(entities: List<TransactionEntity>) {
        entities.forEach { upsert(it) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringExisting(entities: List<TransactionEntity>): List<Long>

    /** Inserts only the ids that do not exist yet, deleted rows included, in one transaction. Returns how many. */
    @Transaction
    suspend fun insertMissing(entities: List<TransactionEntity>): Int =
        insertIgnoringExisting(entities).count { it != -1L }

    @Query(
        "UPDATE transactions SET deleted_at = :deletedAt, updated_at = :deletedAt " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE transactions SET deleted_at = NULL, updated_at = :restoredAt " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}

data class OccurrenceMonthRow(val seriesId: String, val month: String)
