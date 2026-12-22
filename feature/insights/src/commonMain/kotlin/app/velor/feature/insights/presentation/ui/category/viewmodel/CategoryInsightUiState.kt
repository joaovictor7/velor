package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.rule.DateRange
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal enum class CategoryInsightStatus { Loading, Ready, NotFound, Error }

internal data class MonthBar(val month: YearMonth, val cents: Long, val fraction: Float)

internal data class CategoryInsightUiState(
    val status: CategoryInsightStatus = CategoryInsightStatus.Loading,
    val today: LocalDate? = null,
    val currencyCode: String = FinanceLimits.DEFAULT_CURRENCY,
    val hasOtherCurrencies: Boolean = false,
    val name: String = "",
    val icon: CategoryIcon = CategoryIcon.TAG,
    val editable: Boolean = false,
    val range: DateRange? = null,
    val accountLabels: List<String> = emptyList(),
    val includePending: Boolean = false,
    val cents: Long = 0L,
    val percent: Int = 0,
    val averageCents: Long? = null,
    val averageFraction: Float? = null,
    val months: List<MonthBar> = emptyList(),
    val entries: List<LedgerEntry> = emptyList(),
) {
    val monthIsOpen get() = today != null && range?.end?.yearMonth == today.yearMonth

    val currentMonthLastDay get() = today?.yearMonth?.lastDay

    val shownEnd
        get() = range?.end?.let { if (includePending && it == today) it.yearMonth.lastDay else it }

    val wholeMonth
        get() = range?.let {
            val month = it.start.yearMonth
            it.start.day == 1 && it.end.yearMonth == month && (it.end == month.lastDay || it.end == today)
        } == true

    fun setLoading() = copy(status = CategoryInsightStatus.Loading)

    fun setError() = copy(status = CategoryInsightStatus.Error)
}
