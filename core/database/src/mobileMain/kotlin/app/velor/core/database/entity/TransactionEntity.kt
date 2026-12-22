package app.velor.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["account_id", "date"]),
        Index(value = ["counter_account_id", "date"]),
        Index(value = ["series_id"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    val date: String,
    @ColumnInfo(defaultValue = "0") val settled: Boolean = false,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "counter_account_id") val counterAccountId: String?,
    @ColumnInfo(name = "counter_amount_cents") val counterAmountCents: Long? = null,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    val currency: String,
    val description: String,
    @ColumnInfo(name = "excluded_from_totals") val excludedFromTotals: Boolean,
    @ColumnInfo(name = "series_id") val seriesId: String?,
    @ColumnInfo(name = "installment_number") val installmentNumber: Int?,
    @ColumnInfo(name = "occurrence_month") val occurrenceMonth: String?,
    @ColumnInfo(name = "auto_settle") val autoSettle: Boolean,
    @ColumnInfo(name = "on_next_statement", defaultValue = "0") val onNextStatement: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    val version: Long = 0,
    @ColumnInfo(name = "pending_seq", defaultValue = "0") val pendingSeq: Long = 0,
)
