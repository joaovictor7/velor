package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate

data class SeriesDraft(
    val id: String,
    val kind: SeriesKind,
    val type: TransactionType,
    val amountMagnitudeCents: Long,
    val installments: Int? = null,
    val date: LocalDate,
    val firstSettled: Boolean,
    val afterStatementClosing: Boolean = false,
    val autoSettle: Boolean = true,
    val accountId: String,
    val categoryId: String,
    val description: String = "",
    val tagIds: List<String> = emptyList(),
    val excludedFromTotals: Boolean = false,
)
