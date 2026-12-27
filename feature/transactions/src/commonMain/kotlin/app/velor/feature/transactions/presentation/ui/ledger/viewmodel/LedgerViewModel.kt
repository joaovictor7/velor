package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.designsystem.component.toast.SettleMessages
import app.velor.core.designsystem.component.toast.settleWithMessage
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.transactions.LedgerFilter
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.LedgerScreenAnalytic
import app.velor.feature.transactions.presentation.message.TransactionMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

private const val SEARCH_DEBOUNCE_MILLIS = 200L

internal class LedgerViewModel(
    key: LedgerNavKey?,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val institutions: InstitutionRepository,
    private val settleEntry: SettleEntryUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val entryTitles: suspend () -> GenericEntryTitles,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<LedgerUiState>, UiEvent<LedgerUiEvent>, LedgerIntentReceiver {

    override val intentReceiver = this

    private val initial = initialSelection(key)
    private val selection = MutableStateFlow(initial)

    private val _uiState = MutableStateFlow(
        LedgerUiState(month = initial.month, filter = initial.filter),
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LedgerUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val queryInput = MutableStateFlow("")
    private var observeJob: Job? = null
    private var todayMonth = clock.today().yearMonth

    init {
        observe()
        observeQuery()
        observeToday()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(LedgerScreenAnalytic))
            }
        }
    }

    override fun previousMonth() = selectMonth(_uiState.value.month.minus(1, DateTimeUnit.MONTH))

    override fun nextMonth() = selectMonth(_uiState.value.month.plus(1, DateTimeUnit.MONTH))

    override fun selectMonth(month: YearMonth) {
        if (month == _uiState.value.month) return
        _uiState.update { it.copy(month = month) }
        selection.update {
            val next = it.copy(month = month)
            next.copy(scroll = ScrollRequest(it.scroll.id + 1, defaultTarget(month, next.filter, next.query)))
        }
    }

    override fun selectFilter(filter: StatementFilter) {
        _uiState.update { it.copy(filter = filter) }
        changeSelection { it.copy(filter = filter, futureExpanded = null) }
    }

    override fun toggleSearch() {
        val searching = !_uiState.value.searching
        _uiState.update { it.copy(searching = searching, query = "") }
        queryInput.value = ""
        if (!searching && selection.value.query.isNotEmpty()) {
            changeSelection { it.copy(query = "", futureExpanded = null) }
        }
    }

    override fun setQuery(query: String) {
        if (!_uiState.value.searching) return
        _uiState.update { it.copy(query = query) }
        queryInput.value = query
    }

    override fun setFutureExpanded(expanded: Boolean) {
        selection.update { it.copy(futureExpanded = expanded) }
    }

    override fun returnToToday() {
        val month = clock.today().yearMonth
        _uiState.update { it.copy(month = month, filter = StatementFilter.ALL, searching = false, query = "") }
        queryInput.value = ""
        selection.update {
            Selection(month, StatementFilter.ALL, "", ScrollRequest(it.scroll.id + 1, ScrollTarget.Today))
        }
    }

    override fun openEntry(id: String) {
        _uiEvent.emitEvent(LedgerUiEvent.NavigateTo(NavigationModel(TransactionDetailNavKey(id))))
    }

    override fun selectEntry(id: String) {
        _uiState.update { it.copy(selectedId = id) }
    }

    override fun closeEntry(id: String) {
        _uiState.update { if (it.selectedId == id) it.copy(selectedId = null) else it }
    }

    override fun scrollHandled(id: Int) {
        _uiState.update { if (id > it.scrollHandled) it.copy(scrollHandled = id) else it }
    }

    private val settleMessages = SettleMessages(
        paid = TransactionMessage.MarkedPaid,
        received = TransactionMessage.MarkedReceived,
        paidToday = TransactionMessage.MarkedPaidToday,
        receivedToday = TransactionMessage.MarkedReceivedToday,
        pending = TransactionMessage.MarkedPending,
        failed = TransactionMessage.Failed,
    )

    override fun payEntry(id: String) = settle(id, paid = true)

    override fun markEntryPending(id: String) = settle(id, paid = false)

    override fun confirmOverduePayment(payment: OverduePayment) {
        val id = _uiState.value.overduePayment?.id ?: return
        dismissOverduePayment()
        settle(id, paid = true, payment)
    }

    override fun dismissOverduePayment() {
        _uiState.update { it.copy(overduePayment = null) }
    }

    private fun settle(id: String, paid: Boolean, payment: OverduePayment? = null) {
        viewModelScope.launch {
            settleEntry.settleWithMessage(id, paid, messenger, asyncTaskUtils, settleMessages, payment) {
                _uiState.update { state -> state.copy(overduePayment = state.entries.firstOrNull { it.id == id }) }
            }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(status = LedgerStatus.Loading) }
        observe()
    }

    private fun initialSelection(key: LedgerNavKey?): Selection {
        val day = key?.day
        val month = key?.month?.let(YearMonth::parse) ?: day?.yearMonth ?: clock.today().yearMonth
        val filter = key?.filter?.toStatementFilter() ?: StatementFilter.ALL
        val target = if (day != null) ScrollTarget.Day(day) else defaultTarget(month, filter, "")
        return Selection(month, filter, "", ScrollRequest(1, target))
    }

    private fun changeSelection(change: (Selection) -> Selection) {
        selection.update { current ->
            val next = change(current)
            next.copy(scroll = ScrollRequest(current.scroll.id + 1, ScrollTarget.Top))
        }
    }

    private fun defaultTarget(month: YearMonth, filter: StatementFilter, query: String): ScrollTarget =
        if (filter != StatementFilter.TO_RESOLVE && query.isBlank() && month == clock.today().yearMonth) {
            ScrollTarget.Today
        } else {
            ScrollTarget.Top
        }

    private fun observeToday() {
        viewModelScope.launch {
            val months = clock.observeToday().map { it.yearMonth }.distinctUntilChanged()
            asyncTaskUtils.runFlowTask(flow = months) { month ->
                val previous = todayMonth
                todayMonth = month
                if (month != previous && selection.value.month == previous) followToday(month)
            }
        }
    }

    private fun followToday(month: YearMonth) {
        _uiState.update { it.copy(month = month) }
        selection.update {
            val target = defaultTarget(month, it.filter, it.query)
            it.copy(month = month, scroll = ScrollRequest(it.scroll.id + 1, target))
        }
    }

    @OptIn(FlowPreview::class)
    private fun observeQuery() {
        viewModelScope.launch {
            queryInput
                .debounce { if (it.isEmpty()) 0L else SEARCH_DEBOUNCE_MILLIS }
                .distinctUntilChanged()
                .collect { query ->
                    if (selection.value.query == query) return@collect
                    changeSelection { it.copy(query = query, futureExpanded = null) }
                }
        }
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = flow {
                    val titles = entryTitles()
                    emitAll(
                        combine(
                            observeLedger(),
                            categories.observeAll(),
                            series.observeAll(),
                            selection,
                            institutions.observeLogos(),
                        ) { ledger, categoryList, seriesList, current, logoByIspb ->
                            snapshotOf(ledger, categoryList, seriesList, current, titles, logoByIspb)
                        }.flowOn(computation),
                    )
                },
                onError = { _uiState.update { it.copy(status = LedgerStatus.Error) } },
            ) { snapshot ->
                _uiState.update {
                    it.copy(
                        status = LedgerStatus.Ready,
                        balanceCents = snapshot.balanceCents,
                        resultCents = snapshot.resultCents,
                        forecastResultCents = snapshot.forecastResultCents,
                        currencyCode = snapshot.currencyCode,
                        hasOtherCurrencies = snapshot.hasOtherCurrencies,
                        today = snapshot.today,
                        items = snapshot.items,
                        itemsMonth = snapshot.month,
                        monthWide = snapshot.monthWide,
                        scroll = snapshot.scroll,
                        showsResults = snapshot.showsResults,
                        searchSummary = snapshot.searchSummary,
                    ).refreshOverduePayment().refreshSelection()
                }
            }
        }
    }

    private fun LedgerFilter.toStatementFilter() = when (this) {
        LedgerFilter.ALL -> StatementFilter.ALL
        LedgerFilter.TO_RESOLVE -> StatementFilter.TO_RESOLVE
        LedgerFilter.INCOME -> StatementFilter.INCOME
        LedgerFilter.EXPENSE -> StatementFilter.EXPENSE
    }
}
