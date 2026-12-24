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

    /** Recurring series not deleted, ended ones included: the caller knows today and decides which are still open. */
    @Query(
        "SELECT * FROM transaction_series WHERE kind IN ('MONTHLY', 'YEARLY') AND deleted_at IS NULL " +
            "ORDER BY created_at, id",
    )
    suspend fun getMonthly(): List<TransactionSeriesEntity>

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM transaction_series ORDER BY created_at, id")
    suspend fun findAll(): List<TransactionSeriesEntity>

    /** Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data. */
    @Upsert
    suspend fun rawUpsert(entity: TransactionSeriesEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id, and marks it pending. */
    @Transaction
    suspend fun upsert(entity: TransactionSeriesEntity) {
        val stored = find(entity.id)
        rawUpsert(
            if (stored == null) {
                entity.copy(pendingSeq = 1)
            } else {
                entity.copy(version = stored.version, deletedAt = stored.deletedAt, pendingSeq = stored.pendingSeq + 1)
            },
        )
    }

    /** Writes the row as the server sent it, `version` and `deleted_at` included, without marking it pending. */
    @Transaction
    suspend fun upsertFromServer(entity: TransactionSeriesEntity) = rawUpsert(entity.copy(pendingSeq = 0))

    /** Rows with a local change not yet sent, deleted ones included, leaving out the ids in [skip]. */
    @Query(
        "SELECT * FROM transaction_series WHERE pending_seq > 0 AND id NOT IN (:skip) ORDER BY created_at, id LIMIT :limit",
    )
    suspend fun findPendingExcept(limit: Int, skip: List<String>): List<TransactionSeriesEntity>

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM transaction_series WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<TransactionSeriesEntity>

    @Query("SELECT COUNT(*) FROM transaction_series WHERE pending_seq > 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(pending_seq), 0) FROM transaction_series")
    fun observePendingStamp(): Flow<Long>

    @Query(
        "UPDATE transaction_series SET pending_seq = 0, deleted_at = COALESCE(deleted_at, :deletedAt) " +
            "WHERE id = :id AND pending_seq = :seen",
    )
    suspend fun clearPending(id: String, seen: Long, deletedAt: Long?): Int

    @Query("UPDATE transaction_series SET version = MAX(version, :version) WHERE id = :id")
    suspend fun raiseVersion(id: String, version: Long)

    /**
     * Records the `version` the server gave and clears the pending mark only if the row is still at the change [seen]
     * when it was read. With [deletedAt], the server holds the row as deleted: an unchanged row is marked deleted,
     * keeping an earlier deletion time, and a changed one is left as it is. Returns whether the mark was cleared.
     */
    @Transaction
    suspend fun confirmSent(id: String, seen: Long, version: Long, deletedAt: Long? = null): Boolean {
        val cleared = clearPending(id, seen, deletedAt) > 0
        if (cleared || deletedAt == null) raiseVersion(id, version)
        return cleared
    }

    @Query(
        "UPDATE transaction_series SET deleted_at = :deletedAt, updated_at = :deletedAt, " +
            "pending_seq = pending_seq + 1 WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE transaction_series SET deleted_at = NULL, updated_at = :restoredAt, " +
            "pending_seq = pending_seq + 1 WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
