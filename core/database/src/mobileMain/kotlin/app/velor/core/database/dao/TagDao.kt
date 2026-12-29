package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags WHERE deleted_at IS NULL ORDER BY created_at, id")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun find(id: String): TagEntity?

    @Query("SELECT * FROM tags ORDER BY created_at, id")
    suspend fun findAll(): List<TagEntity>

    @Upsert
    suspend fun rawUpsert(entity: TagEntity)

    @Transaction
    suspend fun upsert(entity: TagEntity) {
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
    suspend fun upsertFromServer(entity: TagEntity) = rawUpsert(entity.copy(pendingSeq = 0))

    @Query(
        "SELECT * FROM tags WHERE pending_seq > 0 AND id NOT IN (:skip) ORDER BY created_at, id LIMIT :limit",
    )
    suspend fun findPendingExcept(limit: Int, skip: List<String>): List<TagEntity>

    @Query("SELECT * FROM tags WHERE id IN (:ids)")
    suspend fun findByIds(ids: List<String>): List<TagEntity>

    @Query("SELECT COUNT(*) FROM tags WHERE pending_seq > 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT id FROM tags WHERE pending_seq > 0")
    fun observePendingIds(): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(pending_seq), 0) FROM tags")
    fun observePendingStamp(): Flow<Long>

    @Query(
        "UPDATE tags SET pending_seq = 0, deleted_at = COALESCE(deleted_at, :deletedAt) " +
            "WHERE id = :id AND pending_seq = :seen",
    )
    suspend fun clearPending(id: String, seen: Long, deletedAt: Long?): Int

    @Query("UPDATE tags SET version = MAX(version, :version) WHERE id = :id")
    suspend fun raiseVersion(id: String, version: Long)

    @Transaction
    suspend fun confirmSent(id: String, seen: Long, version: Long, deletedAt: Long? = null): Boolean {
        val cleared = clearPending(id, seen, deletedAt) > 0
        if (cleared || deletedAt == null) raiseVersion(id, version)
        return cleared
    }

    @Query(
        "UPDATE tags SET deleted_at = :deletedAt, updated_at = :deletedAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    @Query(
        "UPDATE tags SET deleted_at = NULL, updated_at = :restoredAt, pending_seq = pending_seq + 1 " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
