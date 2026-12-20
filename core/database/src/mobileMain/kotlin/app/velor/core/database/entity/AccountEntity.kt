package app.velor.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sigla: String,
    val kind: String,
    val currency: String,
    @ColumnInfo(name = "opening_balance_cents") val openingBalanceCents: Long,
    @ColumnInfo(name = "opening_date") val openingDate: String,
    @ColumnInfo(name = "include_in_total") val includeInTotal: Boolean,
    @ColumnInfo(name = "settle_installments_from") val settleInstallmentsFrom: String?,
    @ColumnInfo(name = "institution_ispb") val institutionIspb: String? = null,
    @ColumnInfo(name = "statement_closing_day") val statementClosingDay: Int? = null,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    val version: Long = 0,
    @ColumnInfo(name = "pending_seq", defaultValue = "0") val pendingSeq: Long = 0,
)
