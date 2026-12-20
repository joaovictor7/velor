package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.TransactionSeriesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionSeriesDao {

    @Query("SELECT * FROM transaction_series WHERE deleted_at IS NULL ORDER BY created_at, id")
    fun observeAll(): Flow<List<TransactionSeriesEntity>>

    @Query("SELECT * FROM transaction_series WHERE deleted_at IS NULL ORDER BY created_at, id")
    suspend fun getAll(): List<TransactionSeriesEntity>

    @Query("SELECT * FROM transaction_series WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): TransactionSeriesEntity?

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM transaction_series WHERE id = :id")
    suspend fun find(id: String): TransactionSeriesEntity?

    /** Includes rows marked as deleted. */
    @Query("SELECT EXISTS(SELECT 1 FROM transaction_series WHERE account_id = :accountId)")
    suspend fun hasAnyOnAccount(accountId: String): Boolean

    /** Monthly series not deleted, ended ones included: the caller knows today and decides which are still open. */
    @Query("SELECT * FROM transaction_series WHERE kind = 'MONTHLY' AND deleted_at IS NULL ORDER BY created_at, id")
    suspend fun getMonthly(): List<TransactionSeriesEntity>

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM transaction_series ORDER BY created_at, id")
    suspend fun findAll(): List<TransactionSeriesEntity>

    /** Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data. */
    @Upsert
    suspend fun rawUpsert(entity: TransactionSeriesEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id. */
    @Transaction
    suspend fun upsert(entity: TransactionSeriesEntity) {
        val stored = find(entity.id)
        rawUpsert(if (stored == null) entity else entity.copy(version = stored.version, deletedAt = stored.deletedAt))
    }

    @Query(
        "UPDATE transaction_series SET deleted_at = :deletedAt, updated_at = :deletedAt " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE transaction_series SET deleted_at = NULL, updated_at = :restoredAt " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
