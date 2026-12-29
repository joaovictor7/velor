package app.velor.feature.insights.presentation.ui.insights.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsFilter
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.rule.monthlyFlow
import app.velor.core.domain.finance.rule.hasOtherFlowCurrencies
import app.velor.core.domain.finance.rule.insightsAccounts
import app.velor.core.domain.finance.rule.scopedInsightsFilter
import app.velor.core.domain.finance.rule.shownMonth
import app.velor.core.domain.finance.rule.spendingReport
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.tags.TagsNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.analytic.screen.CategoryInsightScreenAnalytic
import app.velor.feature.insights.analytic.screen.InsightsScreenAnalytic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

internal class InsightsViewModel(
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val tags: Flow<List<Tag>> = flowOf(emptyList()),
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<InsightsUiState>, UiEvent<InsightsUiEvent>, InsightsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(InsightsUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<InsightsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
        observeTags()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(InsightsScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun selectTab(tab: InsightsTab) = _uiState.update { it.copy(tab = tab) }

    override fun entryAnimationShown(entry: InsightsEntry) = _uiState.update { it.copy(shownEntry = entry) }

    override fun openFilters() = _uiState.update { it.copy(filterOpen = true) }

    override fun closeFilters() = _uiState.update { it.copy(filterOpen = false) }

    override fun previousMonth() = moveMonth(-1)

    override fun nextMonth() = moveMonth(1)

    override fun openMonth(month: YearMonth) {
        updateFilter { filter, today -> filter.showing(month, today) }
        selectTab(InsightsTab.Categories)
    }

    override fun selectPeriod(period: InsightsPeriod) = updateFilter { filter, today ->
        filter.copy(
            period = period,
            customRange = if (period == InsightsPeriod.CUSTOM) {
                filter.customRange ?: defaultRange(today)
            } else {
                filter.customRange
            },
        )
    }

    override fun setCustomRange(start: LocalDate, end: LocalDate) = updateFilter { filter, today ->
        val last = minOf(end, today)
        filter.copy(customRange = DateRange(minOf(start, last), last))
    }

    override fun toggleAccount(id: String) = updateFilter { filter, _ ->
        val ids = if (id in filter.accountIds) filter.accountIds - id else filter.accountIds + id
        filter.copy(accountIds = ids)
    }

    override fun clearAccounts() = updateFilter { filter, _ -> filter.copy(accountIds = emptySet()) }

    override fun setIncludePending(includePending: Boolean) =
        updateFilter { filter, _ -> filter.copy(includePending = includePending) }

    override fun clearFilters() = updateFilter { _, _ -> InsightsFilter() }

    override fun openTags() {
        _uiEvent.emitEvent(InsightsUiEvent.NavigateTo(NavigationModel(TagsNavKey)))
    }

    override fun openCategory(id: String) {
        _uiEvent.emitEvent(InsightsUiEvent.NavigateTo(NavigationModel(_uiState.value.categoryKey(id))))
    }

    override fun selectCategory(id: String) {
        if (id != _uiState.value.selectedCategoryId) sendOpenCategoryAnalytic()
        _uiState.update { it.copy(selectedCategoryId = id) }
    }

    private fun sendOpenCategoryAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(CategoryInsightScreenAnalytic))
            }
        }
    }

    private fun moveMonth(months: Int) = updateFilter { filter, today ->
        filter.showing(filter.shownMonth(today).plus(months, DateTimeUnit.MONTH), today)
    }

    private fun InsightsFilter.showing(month: YearMonth, today: LocalDate) =
        copy(period = InsightsPeriod.MONTH, month = month.takeIf { it < today.yearMonth })

    private fun defaultRange(today: LocalDate) = DateRange(today.yearMonth.firstDay, today)

    private fun updateFilter(transform: (InsightsFilter, LocalDate) -> InsightsFilter) {
        _uiState.update { state ->
            val today = state.data?.today ?: return@update state
            state.copy(filter = transform(state.filter, today))
        }
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger.observeUnlessSyncing(),
                    categories.observeAll(),
                    _uiState.map { it.filter }.distinctUntilChanged(),
                ) { ledger, categoryList, filter ->
                    ledger?.let { dataOf(it, categoryList, filter) }
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { data -> _uiState.update { state -> data?.let(state::withData) ?: state.setLoading() } }
        }
    }

    private fun observeTags() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = tags.map { it.isNotEmpty() }.distinctUntilChanged(),
                onError = { _uiState.update { it.copy(hasTags = false) } },
            ) { hasTags -> _uiState.update { it.copy(hasTags = hasTags) } }
        }
    }

    private fun dataOf(ledger: Ledger, categoryList: List<Category>, filter: InsightsFilter): InsightsData {
        val principal = ledger.principalCurrency
        val principalAccounts = ledger.insightsAccounts
        val scoped = ledger.scopedInsightsFilter(filter)
        val onlyOtherCurrencies = ledger.accounts.none { it.currency == principal } &&
            ledger.accounts.any { it.currency != principal }
        val report = ledger.spendingReport(scoped, categoryList)
        val names = categoryList.associate { it.id to it.name }
        val icons = categoryList.associate { it.id to it.displayIcon }
        val flow = ledger.monthlyFlow(scoped)
        val flowPeak = flow.maxOf { maxOf(it.incomeCents, it.expenseCents) }.coerceAtLeast(1L)
        return InsightsData(
            today = ledger.today,
            currencyCode = principal,
            hasOtherCurrencies = ledger.hasOtherFlowCurrencies(report.range),
            range = report.range,
            previousRange = report.previousRange,
            totalCents = report.totalCents,
            previousTotalCents = report.previousTotalCents,
            afterTodayCents = report.afterTodayCents,
            variation = report.variation,
            empty = when {
                report.totalCents > 0L -> InsightsEmpty.None
                onlyOtherCurrencies -> InsightsEmpty.OnlyOtherCurrencies
                ledger.transactions.isEmpty() -> InsightsEmpty.NoData
                report.incomeCents > 0L -> InsightsEmpty.OnlyIncome
                else -> InsightsEmpty.NoSpending
            },
            ranking = report.categories.map {
                RankedCategory(
                    id = it.categoryId,
                    name = names[it.categoryId],
                    cents = it.cents,
                    percent = it.percent,
                    fraction = it.fraction,
                    variation = it.variation,
                    icon = icons[it.categoryId] ?: CategoryIcon.TAG,
                    previousFraction = it.previousFraction,
                )
            },
            rise = report.biggestRise?.let {
                Highlight(names[it.categoryId], it.deltaCents, it.categoryId, icons[it.categoryId] ?: CategoryIcon.TAG)
            },
            drop = report.biggestDrop?.let {
                Highlight(names[it.categoryId], -it.deltaCents, it.categoryId, icons[it.categoryId] ?: CategoryIcon.TAG)
            },
            flow = flow.map {
                FlowBar(
                    month = it.month,
                    incomeCents = it.incomeCents,
                    expenseCents = it.expenseCents,
                    leftoverCents = it.leftoverCents,
                    incomeFraction = it.incomeCents.toFloat() / flowPeak,
                    expenseFraction = it.expenseCents.toFloat() / flowPeak,
                )
            },
            flowEmpty = flow.all { it.incomeCents == 0L && it.expenseCents == 0L },
            accounts = principalAccounts
                .sortedBy { it.name.lowercase() }
                .map { InsightsAccount(it.id, it.sigla, it.name) },
            filter = scoped,
        )
    }
}
