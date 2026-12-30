package app.velor.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import app.velor.core.database.entity.AlertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertDao {

    @Query("SELECT * FROM alerts ORDER BY notify_at, id")
    fun observeAll(): Flow<List<AlertEntity>>

    @Query("SELECT * FROM alerts WHERE notify_at > :now ORDER BY notify_at, id")
    suspend fun findAfter(now: Long): List<AlertEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entities: List<AlertEntity>)

    @Query("DELETE FROM alerts WHERE (notify_at > :now AND id NOT IN (:keptIds)) OR notify_at < :discardBefore")
    suspend fun deleteOutside(now: Long, discardBefore: Long, keptIds: List<String>)

    @Transaction
    suspend fun replaceUpcoming(planned: List<AlertEntity>, now: Long, discardBefore: Long): List<AlertEntity> {
        val (upcoming, passed) = planned.partition { it.notifyAt > now }
        deleteOutside(now, discardBefore, passed.map { it.id })
        insertMissing(upcoming)
        return findAfter(now)
    }

    @Query("UPDATE alerts SET read = 1 WHERE notify_at <= :until AND read = 0")
    suspend fun markAllRead(until: Long)

    @Query("UPDATE alerts SET read = 1 WHERE type = :type AND day = :day AND read = 0")
    suspend fun markGroupRead(type: String, day: String)
}
