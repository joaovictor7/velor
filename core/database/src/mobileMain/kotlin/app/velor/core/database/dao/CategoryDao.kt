package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories WHERE deleted_at IS NULL ORDER BY created_at, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE deleted_at IS NULL ORDER BY created_at, id")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): CategoryEntity?

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun find(id: String): CategoryEntity?

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM categories ORDER BY created_at, id")
    suspend fun findAll(): List<CategoryEntity>

    /** Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data. */
    @Upsert
    suspend fun rawUpsert(entity: CategoryEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id, and marks it pending. */
    @Transaction
    suspend fun upsert(entity: CategoryEntity) {
        val stored = find(entity.id)
        rawUpsert(
            if (stored == null) {
                entity.copy(pendingSeq = 1)
            } else {
                entity.copy(version = stored.version, deletedAt = stored.deletedAt, pendingSeq = stored.pendingSeq + 1)
            },
        )
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringExisting(entities: List<CategoryEntity>): List<Long>

    /**
     * Inserts, marked pending, the ids that do not exist yet, deleted rows included, in one transaction. Returns how
     * many.
     */
    @Transaction
    suspend fun insertMissing(entities: List<CategoryEntity>): Int =
        insertIgnoringExisting(entities.map { it.copy(pendingSeq = 1) }).count { it != -1L }

    /** Writes the row as the server sent it, `version` and `deleted_at` included, without marking it pending. */
    @Transaction
    suspend fun upsertFromServer(entity: CategoryEntity) = rawUpsert(entity.copy(pendingSeq = 0))

    /** Rows with a local change not yet sent, deleted ones included, leaving out the ids in [skip]. */
    @Query(
        "SELECT * FROM categories WHERE pending_seq > 0 AND id NOT IN (:skip) ORDER BY created_at, id LIMIT :limit",
    )
    suspend fun findPendingExcept(limit: Int, skip: List<String>): List<CategoryEntity>

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM categories WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories WHERE pending_seq > 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT id FROM categories WHERE pending_seq > 0")
    fun observePendingIds(): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(pending_seq), 0) FROM categories")
    fun observePendingStamp(): Flow<Long>

    @Query(
        "UPDATE categories SET pending_seq = 0, deleted_at = COALESCE(deleted_at, :deletedAt) " +
            "WHERE id = :id AND pending_seq = :seen",
    )
    suspend fun clearPending(id: String, seen: Long, deletedAt: Long?): Int

    @Query("UPDATE categories SET version = MAX(version, :version) WHERE id = :id")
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
        "UPDATE categories SET deleted_at = :deletedAt, updated_at = :deletedAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE categories SET deleted_at = NULL, updated_at = :restoredAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
