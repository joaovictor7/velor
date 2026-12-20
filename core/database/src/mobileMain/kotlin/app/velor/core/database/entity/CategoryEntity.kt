package app.velor.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sigla: String,
    val flow: String,
    @ColumnInfo(name = "system_key") val systemKey: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    val version: Long = 0,
    val icon: String? = null,
    @ColumnInfo(name = "pending_seq", defaultValue = "0") val pendingSeq: Long = 0,
)
