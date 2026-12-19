package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal enum class CategoryInsightStatus { Loading, Ready, NotFound, Error }

internal data class MonthBar(val month: YearMonth, val cents: Long, val fraction: Float)

internal data class CategoryInsightUiState(
    val status: CategoryInsightStatus = CategoryInsightStatus.Loading,
    val today: LocalDate? = null,
    val name: String = "",
    val sigla: String = "",
    val editable: Boolean = false,
    val month: YearMonth? = null,
    val cents: Long = 0L,
    val percent: Int = 0,
    val averageCents: Long = 0L,
    val months: List<MonthBar> = emptyList(),
    val entries: List<LedgerEntry> = emptyList(),
) {
    val monthIsOpen get() = today != null && month == today.yearMonth

    fun setLoading() = copy(status = CategoryInsightStatus.Loading)

    fun setError() = copy(status = CategoryInsightStatus.Error)
}
