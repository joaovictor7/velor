package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import app.velor.core.database.entity.SyncStateEntity
import kotlinx.coroutines.flow.Flow

/** The single row of the synchronization state; it is created on the first write and read as the default before. */
@Dao
interface SyncStateDao {

    @Query("SELECT * FROM sync_state WHERE id = 1")
    suspend fun find(): SyncStateEntity?

    @Query("SELECT * FROM sync_state WHERE id = 1")
    fun observe(): Flow<SyncStateEntity?>

    @Upsert
    suspend fun put(entity: SyncStateEntity)

    @Transaction
    suspend fun saveCursor(cursor: String) {
        put((find() ?: SyncStateEntity()).copy(cursor = cursor))
    }

    @Transaction
    suspend fun recordSuccess(at: Long) {
        put((find() ?: SyncStateEntity()).copy(lastSuccessAt = at, lastAttemptAt = at, lastError = null))
    }

    @Transaction
    suspend fun recordFailure(at: Long, code: String) {
        put((find() ?: SyncStateEntity()).copy(lastAttemptAt = at, lastError = code))
    }
}
