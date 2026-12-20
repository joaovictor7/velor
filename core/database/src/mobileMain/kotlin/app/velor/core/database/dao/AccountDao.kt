package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts WHERE deleted_at IS NULL ORDER BY created_at, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE deleted_at IS NULL ORDER BY created_at, id")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id AND deleted_at IS NULL")
    suspend fun get(id: String): AccountEntity?

    /** Includes rows marked as deleted. */
    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun find(id: String): AccountEntity?

    /** Includes rows marked as deleted. */
    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun countAll(): Int

    /** Every row, deleted ones included. */
    @Query("SELECT * FROM accounts ORDER BY created_at, id")
    suspend fun findAll(): List<AccountEntity>

    /**
     * Writes the row as given, replacing `version` and `deleted_at`. Meant for applying server data; local writes use
     * [upsert].
     */
    @Upsert
    suspend fun rawUpsert(entity: AccountEntity)

    /** Writes the row keeping the `version` and `deleted_at` already stored for the id. */
    @Transaction
    suspend fun upsert(entity: AccountEntity) {
        val stored = find(entity.id)
        rawUpsert(if (stored == null) entity else entity.copy(version = stored.version, deletedAt = stored.deletedAt))
    }

    @Query(
        "UPDATE accounts SET deleted_at = :deletedAt, updated_at = :deletedAt " +
            "WHERE id = :id AND deleted_at IS NULL",
    )
    suspend fun softDelete(id: String, deletedAt: Long)

    /** Clears the deleted mark of the row; does nothing when it is not deleted. */
    @Query(
        "UPDATE accounts SET deleted_at = NULL, updated_at = :restoredAt " +
            "WHERE id = :id AND deleted_at IS NOT NULL",
    )
    suspend fun restore(id: String, restoredAt: Long)
}
