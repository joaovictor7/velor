package app.velor.feature.insights.presentation.ui.category.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.rule.InsightsFilter
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.categoryDetail
import app.velor.core.domain.finance.rule.hasOtherFlowCurrencies
import app.velor.core.domain.finance.rule.periods
import app.velor.core.domain.finance.rule.scopedInsightsFilter
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.analytic.screen.CategoryInsightScreenAnalytic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal class CategoryInsightViewModel(
    private var key: CategoryInsightNavKey,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val institutionRepository: InstitutionRepository,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<CategoryInsightUiState>, UiEvent<CategoryInsightUiEvent>, CategoryInsightIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(CategoryInsightUiState(categoryId = key.categoryId))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<CategoryInsightUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(CategoryInsightScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun show(key: CategoryInsightNavKey) {
        if (key == this.key) return
        if (key.categoryId != this.key.categoryId) {
            _uiState.value = CategoryInsightUiState(categoryId = key.categoryId)
        }
        this.key = key
        observe()
    }

    override fun entryAnimationShown() = _uiState.update { it.copy(animateEntry = false) }

    override fun edit() = navigate(CategoryEditNavKey(categoryId = key.categoryId))

    override fun openEntry(id: String) = navigate(TransactionDetailNavKey(id))

    private fun navigate(navKey: NavKey) {
        _uiEvent.emitEvent(CategoryInsightUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                    institutionRepository.observeLogos(),
                ) { ledger, list, seriesList, logoByIspb ->
                    stateOf(ledger, list, seriesList, logoByIspb)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state -> _uiState.update { state.copy(animateEntry = it.animateEntry) } }
        }
    }

    private fun stateOf(
        ledger: Ledger,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
        logoByIspb: Map<String, String>,
    ): CategoryInsightUiState {
        val category = categoryList.firstOrNull { it.id == key.categoryId }
            ?: return CategoryInsightUiState(
                status = CategoryInsightStatus.NotFound,
                categoryId = key.categoryId,
                today = ledger.today,
            )
        val range = rangeOf(ledger.today)
        val principal = ledger.principalCurrency
        val filter = InsightsFilter(accountIds = key.accountIds.toSet(), includePending = key.includePending)
        val scoped = ledger.scopedInsightsFilter(filter)
        val detail = ledger.categoryDetail(category.id, range, scoped, categoryList)
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
        )
        val peak = detail.months.maxOf { it.cents }.coerceAtLeast(1L)
        return CategoryInsightUiState(
            status = CategoryInsightStatus.Ready,
            categoryId = category.id,
            today = ledger.today,
            currencyCode = principal,
            hasOtherCurrencies = ledger.hasOtherFlowCurrencies(detail.range),
            name = category.name,
            icon = category.displayIcon,
            editable = !category.isProtected,
            range = detail.range,
            shownEnd = detail.range.end.let { if (scoped.includePending) ledger.countedEnd(it) else it },
            accountLabels = ledger.accounts.filter { it.id in scoped.accountIds }.map { it.sigla },
            includePending = scoped.includePending,
            cents = detail.cents,
            percent = detail.percent,
            averageCents = detail.averageCents,
            averageFraction = detail.averageFraction,
            months = detail.months.map { MonthBar(it.month, it.cents, it.cents.toFloat() / peak) },
            entries = detail.entries.map(factory::create),
        )
    }

    private fun rangeOf(today: LocalDate): DateRange {
        val openPeriod = InsightsPeriod.entries.firstOrNull { it.name == key.openPeriod }
        if (openPeriod != null) return InsightsFilter(period = openPeriod).periods(today).current
        return runCatching { DateRange(LocalDate.parse(key.start.orEmpty()), LocalDate.parse(key.end.orEmpty())) }
            .getOrNull() ?: DateRange(today.yearMonth.firstDay, today)
    }
}
