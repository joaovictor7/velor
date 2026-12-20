package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.logosByIspb
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementDay
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.rule.TransactionSearch
import app.velor.core.domain.finance.rule.dayTotals
import app.velor.core.domain.finance.rule.groupTotals
import app.velor.core.domain.finance.rule.statementGroup
import app.velor.core.domain.finance.rule.statementDays
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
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

    private data class Selection(
        val month: YearMonth,
        val filter: StatementFilter,
        val query: String,
        val scroll: ScrollRequest,
    )

    private class Snapshot(
        val balanceCents: Long,
        val resultCents: Long,
        val forecastResultCents: Long,
        val currencyCode: String,
        val hasOtherCurrencies: Boolean,
        val today: LocalDate,
        val items: List<LedgerListItem>,
        val monthWide: Boolean,
        val scroll: ScrollRequest,
    )

    private val initial = initialSelection(key)
    private val selection = MutableStateFlow(initial)

    private val _uiState = MutableStateFlow(
        LedgerUiState(month = initial.month, filter = initial.filter),
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LedgerUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val queryInput = MutableStateFlow("")
    private val logos = MutableStateFlow<Map<String, String>>(emptyMap())
    private var observeJob: Job? = null
    private var logosJob: Job? = null
    private var todayMonth = clock.today().yearMonth

    init {
        observeLogos()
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

    override fun previousMonth() = moveMonth(-1)

    override fun nextMonth() = moveMonth(1)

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
        changeSelection { it.copy(filter = filter) }
    }

    override fun toggleSearch() {
        val searching = !_uiState.value.searching
        _uiState.update { it.copy(searching = searching, query = "") }
        queryInput.value = ""
        if (!searching && selection.value.query.isNotEmpty()) changeSelection { it.copy(query = "") }
    }

    override fun setQuery(query: String) {
        if (!_uiState.value.searching) return
        _uiState.update { it.copy(query = query) }
        queryInput.value = query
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

    override fun scrollHandled(id: Int) {
        _uiState.update { if (id > it.scrollHandled) it.copy(scrollHandled = id) else it }
    }

    override fun payEntry(id: String) = settle(id, paid = true)

    override fun markEntryPending(id: String) = settle(id, paid = false)

    private fun settle(id: String, paid: Boolean) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { messenger.show(TransactionMessage.Failed) }) {
                when (val outcome = settleEntry(id, paid)) {
                    is SettleEntryUseCase.Outcome.Paid ->
                        messenger.show(if (outcome.income) TransactionMessage.MarkedReceived else TransactionMessage.MarkedPaid, undo = outcome.undo)
                    is SettleEntryUseCase.Outcome.MarkedPending -> messenger.show(TransactionMessage.MarkedPending, undo = outcome.undo)
                    SettleEntryUseCase.Outcome.Failed -> messenger.show(TransactionMessage.Failed)
                    SettleEntryUseCase.Outcome.InProgress, SettleEntryUseCase.Outcome.Unchanged -> Unit
                }
            }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(status = LedgerStatus.Loading) }
        observeLogos()
        observe()
    }

    private fun initialSelection(key: LedgerNavKey?): Selection {
        val day = key?.day
        val month = key?.month?.let(YearMonth::parse) ?: day?.yearMonth ?: clock.today().yearMonth
        val filter = key?.filter?.toStatementFilter() ?: StatementFilter.ALL
        val target = if (day != null) ScrollTarget.Day(day) else defaultTarget(month, filter, "")
        return Selection(month, filter, "", ScrollRequest(1, target))
    }

    private fun moveMonth(delta: Int) {
        val month = if (delta < 0) {
            _uiState.value.month.minus(1, DateTimeUnit.MONTH)
        } else {
            _uiState.value.month.plus(1, DateTimeUnit.MONTH)
        }
        _uiState.update { it.copy(month = month) }
        changeSelection { it.copy(month = month) }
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
                .collect { query -> if (selection.value.query != query) changeSelection { it.copy(query = query) } }
        }
    }

    private fun observeLogos() {
        logosJob?.cancel()
        logosJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = institutions.observeCatalog().map { it.logosByIspb() }.flowOn(computation),
                onError = {},
            ) { logos.value = it }
        }
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            val titles = entryTitles()
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                    selection,
                    logos,
                ) { ledger, categoryList, seriesList, current, logoByIspb ->
                    snapshotOf(ledger, categoryList, seriesList, current, titles, logoByIspb)
                }.flowOn(computation),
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
                        monthWide = snapshot.monthWide,
                        scroll = snapshot.scroll,
                    )
                }
            }
        }
    }

    private fun snapshotOf(
        ledger: Ledger,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
        current: Selection,
        titles: GenericEntryTitles,
        logoByIspb: Map<String, String>,
    ): Snapshot {
        val search = TransactionSearch(current.query, ledger.accounts, categoryList, titles)
        val days = ledger.statementDays(current.month, current.filter, search)
        val monthWide = current.filter != StatementFilter.TO_RESOLVE && search == null
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
            shownMonth = if (monthWide) current.month else ledger.today.yearMonth,
        )
        val today = ledger.today
        val principal = ledger.principalCurrency
        val showToday = monthWide && current.filter == StatementFilter.ALL && current.month == today.yearMonth
        val group = ledger.statementGroup(current.month, current.filter, search)
        val items = buildList {
            if (group != null) {
                val totals = ledger.groupTotals(group)
                add(
                    LedgerListItem.GroupHeader(
                        purchaseMonth = group.purchaseMonth,
                        totalCents = totals.firstOrNull { it.currency == principal }?.cents,
                        otherTotals = totals.filter { it.currency != principal }
                            .map { CurrencyAmount(cents = it.cents, currencyCode = it.currency) },
                    ),
                )
                group.transactions.forEach { add(LedgerListItem.GroupEntry(factory.create(it))) }
            }
            val shown = if (showToday && days.none { it.date == today }) {
                (days + StatementDay(today, emptyList())).sortedByDescending { it.date }
            } else {
                days
            }
            shown.forEach { day ->
                val isToday = day.date == today && search == null
                val totals = ledger.dayTotals(day)
                add(
                    LedgerListItem.DayHeader(
                        date = day.date,
                        today = isToday,
                        totalCents = totals.firstOrNull { it.currency == principal }?.cents,
                        otherTotals = totals.filter { it.currency != principal }
                            .map { CurrencyAmount(cents = it.cents, currencyCode = it.currency) },
                    ),
                )
                day.transactions.forEach { add(LedgerListItem.Entry(factory.create(it))) }
                if (day.date == today && day.transactions.isEmpty() && showToday) add(LedgerListItem.EmptyToday)
            }
            if (days.isEmpty() && group == null && !showToday) add(LedgerListItem.Empty(emptyReason(current, search != null)))
        }
        val summary = ledger.monthSummary(current.month)
        return Snapshot(
            balanceCents = ledger.totalBalance(),
            resultCents = summary.resultCents,
            forecastResultCents = summary.forecastResultCents,
            currencyCode = principal,
            hasOtherCurrencies = ledger.accounts.any { it.currency != principal },
            today = today,
            items = items,
            monthWide = monthWide,
            scroll = current.scroll,
        )
    }

    private fun emptyReason(current: Selection, searching: Boolean) = when {
        searching -> EmptyReason.NoResults
        current.filter == StatementFilter.TO_RESOLVE -> EmptyReason.AllResolved
        current.filter == StatementFilter.INCOME -> EmptyReason.NoIncome
        current.filter == StatementFilter.EXPENSE -> EmptyReason.NoExpense
        else -> EmptyReason.Month
    }

    private fun LedgerFilter.toStatementFilter() = when (this) {
        LedgerFilter.ALL -> StatementFilter.ALL
        LedgerFilter.TO_RESOLVE -> StatementFilter.TO_RESOLVE
        LedgerFilter.INCOME -> StatementFilter.INCOME
        LedgerFilter.EXPENSE -> StatementFilter.EXPENSE
    }
}
