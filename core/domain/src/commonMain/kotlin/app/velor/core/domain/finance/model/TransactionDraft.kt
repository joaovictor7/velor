package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate

data class TransactionDraft(
    val id: String,
    val type: TransactionType,
    val amountMagnitudeCents: Long,
    val date: LocalDate,
    val settled: Boolean,
    val accountId: String,
    val counterAccountId: String? = null,
    val counterAmountMagnitudeCents: Long? = null,
    val categoryId: String? = null,
    val description: String = "",
    val tagIds: List<String> = emptyList(),
    val excludedFromTotals: Boolean = false,
    val creating: Boolean = true,
)

data class SavedTransaction(val transaction: FinancialTransaction, val previous: FinancialTransaction?)
