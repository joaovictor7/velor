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

    @Query("SELECT * FROM transactions WHERE deleted_at IS NULL ORDER BY date, created_at, id")
    suspend fun getAll(): List<TransactionEntity>

    /** As origin or as transfer destination. */
    @Query(
        "SELECT * FROM transactions WHERE deleted_at IS NULL " +
            "AND (account_id = :accountId OR counter_account_id = :accountId) " +
            "ORDER BY date, created_at, id",
    )
    suspend fun getByAccount(accountId: String): List<TransactionEntity>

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
            "(SELECT id FROM transaction_series WHERE kind IN ('MONTHLY', 'YEARLY') AND deleted_at IS NULL)",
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

    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE deleted_at IS NULL AND instr(',' || tag_ids || ',', ',' || :tagId || ',') > 0",
    )
    suspend fun countByTag(tagId: String): Int

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM transactions ORDER BY created_at, id")
    suspend fun findAll(): List<TransactionEntity>

    /** Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data. */
    @Upsert
    suspend fun rawUpsert(entity: TransactionEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id, and marks it pending. */
    @Transaction
    suspend fun upsert(entity: TransactionEntity) {
        val stored = find(entity.id)
        rawUpsert(
            if (stored == null) {
                entity.copy(pendingSeq = 1)
            } else {
                entity.copy(version = stored.version, deletedAt = stored.deletedAt, pendingSeq = stored.pendingSeq + 1)
            },
        )
    }

    @Transaction
    suspend fun upsertAll(entities: List<TransactionEntity>) {
        entities.forEach { upsert(it) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringExisting(entities: List<TransactionEntity>): List<Long>

    /**
     * Inserts, marked pending, the ids that do not exist yet, deleted rows included, in one transaction. Returns how
     * many.
     */
    @Transaction
    suspend fun insertMissing(entities: List<TransactionEntity>): Int =
        insertIgnoringExisting(entities.map { it.copy(pendingSeq = 1) }).count { it != -1L }

    /** Writes the row as the server sent it, `version` and `deleted_at` included, without marking it pending. */
    @Transaction
    suspend fun upsertFromServer(entity: TransactionEntity) = rawUpsert(entity.copy(pendingSeq = 0))

    /** Rows with a local change not yet sent, deleted ones included, leaving out the ids in [skip]. */
    @Query(
        "SELECT * FROM transactions WHERE pending_seq > 0 AND id NOT IN (:skip) ORDER BY created_at, id LIMIT :limit",
    )
    suspend fun findPendingExcept(limit: Int, skip: List<String>): List<TransactionEntity>

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE pending_seq > 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT id FROM transactions WHERE pending_seq > 0")
    fun observePendingIds(): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(pending_seq), 0) FROM transactions")
    fun observePendingStamp(): Flow<Long>

    @Query(
        "UPDATE transactions SET pending_seq = 0, deleted_at = COALESCE(deleted_at, :deletedAt) " +
            "WHERE id = :id AND pending_seq = :seen",
    )
    suspend fun clearPending(id: String, seen: Long, deletedAt: Long?): Int

    @Query("UPDATE transactions SET version = MAX(version, :version) WHERE id = :id")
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
        "UPDATE transactions SET deleted_at = :deletedAt, updated_at = :deletedAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE transactions SET deleted_at = NULL, updated_at = :restoredAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}

data class OccurrenceMonthRow(val seriesId: String, val month: String)
