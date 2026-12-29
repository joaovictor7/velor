package app.velor.feature.insights.presentation.ui.tag.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.displayIcon
import app.velor.core.domain.finance.rule.tagReport
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.analytic.screen.TagReportScreenAnalytic
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class TagReportViewModel(
    private val key: TagReportNavKey,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val tags: Flow<List<Tag>>,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val institutionRepository: InstitutionRepository,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TagReportUiState>, UiEvent<TagReportUiEvent>, TagReportIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TagReportUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TagReportUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(TagReportScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun edit() = navigate(TagEditNavKey(key.tagId))

    override fun openEntry(id: String) = navigate(TransactionDetailNavKey(id))

    private fun navigate(navKey: NavKey) {
        _uiEvent.emitEvent(TagReportUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    tags,
                    categories.observeAll(),
                    series.observeAll(),
                    institutionRepository.observeLogos(),
                ) { ledger, tagList, categoryList, seriesList, logoByIspb ->
                    stateOf(ledger, tagList, categoryList, seriesList, logoByIspb)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state -> _uiState.value = state }
        }
    }

    private fun stateOf(
        ledger: Ledger,
        tagList: List<Tag>,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
        logoByIspb: Map<String, String>,
    ): TagReportUiState {
        val tag = tagList.firstOrNull { it.id == key.tagId }
            ?: return TagReportUiState(status = TagReportStatus.NotFound)
        val report = ledger.tagReport(tag.id, categoryList)
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
        )
        val categoriesById = categoryList.associateBy { it.id }
        return TagReportUiState(
            status = TagReportStatus.Ready,
            name = tag.name,
            today = ledger.today,
            currencies = report.currencies.map { currency ->
                TagCurrencyBlock(
                    currencyCode = currency.currency,
                    spentCents = currency.spentCents,
                    incomeCents = currency.incomeCents,
                    toPayCents = currency.toPayCents,
                    toReceiveCents = currency.toReceiveCents,
                    splitType = currency.splitType,
                    categories = currency.splitCategories.map { total ->
                        val category = categoriesById[total.categoryId]
                        TagCategoryShare(
                            name = category?.name,
                            icon = category?.displayIcon ?: CategoryIcon.TAG,
                            cents = total.cents,
                            percent = total.percent,
                            fraction = total.fraction,
                        )
                    },
                )
            },
            entries = report.entries.map(factory::create),
            upcoming = report.upcoming.map(factory::create),
        )
    }
}
