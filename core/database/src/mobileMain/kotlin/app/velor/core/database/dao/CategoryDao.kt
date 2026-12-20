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

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id. */
    @Transaction
    suspend fun upsert(entity: CategoryEntity) {
        val stored = find(entity.id)
        rawUpsert(if (stored == null) entity else entity.copy(version = stored.version, deletedAt = stored.deletedAt))
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoringExisting(entities: List<CategoryEntity>): List<Long>

    /** Inserts only the ids that do not exist yet, deleted rows included, in one transaction. Returns how many. */
    @Transaction
    suspend fun insertMissing(entities: List<CategoryEntity>): Int =
        insertIgnoringExisting(entities).count { it != -1L }

    @Query(
        "UPDATE categories SET deleted_at = :deletedAt, updated_at = :deletedAt " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE categories SET deleted_at = NULL, updated_at = :restoredAt " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
