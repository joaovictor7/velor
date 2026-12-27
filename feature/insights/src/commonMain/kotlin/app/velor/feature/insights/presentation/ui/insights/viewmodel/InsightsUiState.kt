package app.velor.feature.insights.presentation.ui.insights.viewmodel

import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsFilter
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Variation
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

private val openPeriods =
    setOf(InsightsPeriod.THIS_MONTH, InsightsPeriod.LAST_THREE_MONTHS, InsightsPeriod.THIS_YEAR)

internal enum class InsightsStatus { Loading, Ready, Error }

internal enum class InsightsTab { Categories, Flow }

internal enum class InsightsEmpty { None, NoData, NoSpending, OnlyIncome, OnlyOtherCurrencies }

internal data class RankedCategory(
    val id: String,
    val name: String?,
    val cents: Long,
    val percent: Int,
    val fraction: Float,
    val variation: Variation,
    val icon: CategoryIcon = CategoryIcon.TAG,
    val previousFraction: Float? = null,
)

internal data class Highlight(
    val name: String?,
    val deltaCents: Long,
    val id: String = "",
    val icon: CategoryIcon = CategoryIcon.TAG,
)

internal data class FlowBar(
    val month: YearMonth,
    val incomeCents: Long,
    val expenseCents: Long,
    val leftoverCents: Long,
    val incomeFraction: Float,
    val expenseFraction: Float,
    val leftoverFraction: Float,
    val leftoverPercent: Int?,
)

internal data class InsightsAccount(val id: String, val sigla: String, val name: String)

internal data class InsightsEntry(val tab: InsightsTab, val filter: InsightsFilter)

internal data class InsightsData(
    val today: LocalDate,
    val currencyCode: String = FinanceLimits.DEFAULT_CURRENCY,
    val hasOtherCurrencies: Boolean = false,
    val range: DateRange,
    val previousRange: DateRange,
    val totalCents: Long,
    val previousTotalCents: Long,
    val afterTodayCents: Long,
    val variation: Variation,
    val empty: InsightsEmpty,
    val ranking: List<RankedCategory>,
    val rise: Highlight?,
    val drop: Highlight?,
    val flow: List<FlowBar>,
    val flowEmpty: Boolean,
    val accounts: List<InsightsAccount>,
    val filter: InsightsFilter = InsightsFilter(),
) {
    val hasPrevious get() = previousTotalCents > 0L
}

internal data class InsightsUiState(
    val status: InsightsStatus = InsightsStatus.Loading,
    val tab: InsightsTab = InsightsTab.Categories,
    val filter: InsightsFilter = InsightsFilter(),
    val filterOpen: Boolean = false,
    val data: InsightsData? = null,
    val shownEntry: InsightsEntry? = null,
    val selectedCategoryId: String? = null,
) {
    val shownCategoryId: String?
        get() {
            val data = data?.takeIf { it.empty == InsightsEmpty.None } ?: return null
            val listed = data.ranking.map { it.id } + listOfNotNull(data.rise?.id, data.drop?.id)
            return selectedCategoryId?.takeIf { it in listed } ?: data.ranking.firstOrNull()?.id
        }

    val shownCategoryKey get() = shownCategoryId?.let(::categoryKey)

    val entry get() = data?.let { InsightsEntry(tab, it.filter) }

    val animateEntry get() = entry != shownEntry

    val activeFilterCount
        get() = filter.accountIds.size + (if (filter.includePending) 1 else 0)

    fun categoryKey(id: String): CategoryInsightNavKey {
        val applied = data?.filter ?: filter
        return CategoryInsightNavKey(
            categoryId = id,
            start = data?.range?.start?.toString(),
            end = data?.range?.end?.toString(),
            accountIds = applied.accountIds.sorted(),
            includePending = applied.includePending,
            openPeriod = applied.period.takeIf { it in openPeriods }?.name,
        )
    }

    fun setLoading() = copy(status = InsightsStatus.Loading)

    fun setError() = copy(status = InsightsStatus.Error)

    fun withData(data: InsightsData): InsightsUiState {
        val known = data.accounts.mapTo(mutableSetOf()) { it.id }
        val ids = filter.accountIds.filterTo(mutableSetOf()) { it in known }
        return copy(
            status = InsightsStatus.Ready,
            data = data,
            filter = if (ids.size == filter.accountIds.size) filter else filter.copy(accountIds = ids),
        )
    }
}
