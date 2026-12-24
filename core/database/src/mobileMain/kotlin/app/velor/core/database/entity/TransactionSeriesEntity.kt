package app.velor.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "transaction_series")
data class TransactionSeriesEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val description: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "excluded_from_totals") val excludedFromTotals: Boolean,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    val currency: String,
    val installments: Int?,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "day_of_month") val dayOfMonth: Int,
    @ColumnInfo(name = "auto_settle", defaultValue = "1") val autoSettle: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    val version: Long = 0,
    @ColumnInfo(name = "pending_seq", defaultValue = "0") val pendingSeq: Long = 0,
)
