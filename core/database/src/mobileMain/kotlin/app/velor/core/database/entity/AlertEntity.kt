package app.velor.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey val id: String,
    val type: String,
    @ColumnInfo(name = "target_id") val targetId: String,
    val day: String,
    @ColumnInfo(name = "notify_at") val notifyAt: Long,
    val read: Boolean = false,
)
