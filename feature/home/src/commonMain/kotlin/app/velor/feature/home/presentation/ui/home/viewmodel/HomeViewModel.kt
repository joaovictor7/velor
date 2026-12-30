package app.velor.feature.home.presentation.ui.home.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.rule.CurrencyAmount
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeByIspb
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.EntryDue
import app.velor.core.domain.finance.rule.FreePerDay
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.MonthSummary
import app.velor.core.domain.finance.rule.biggestSpending
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.dailySpendingShares
import app.velor.core.domain.finance.rule.dueDays
import app.velor.core.domain.finance.rule.dueDate
import app.velor.core.domain.finance.rule.latestTransactions
import app.velor.core.domain.finance.rule.outcomeOf
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.designsystem.component.toast.SettleMessages
import app.velor.core.designsystem.component.toast.settleWithMessage
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.home.NotificationsNavKey
import app.velor.core.router.navkey.insights.InsightsNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navkey.transactions.LedgerFilter
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.home.analytic.screen.HomeScreenAnalytic
import app.velor.feature.home.presentation.message.HomeMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

private const val RESOLVE_LIMIT = 3
private const val RECENT_LIMIT = 5
private const val FULL_SHARE = 100f

private fun MonthSummary.hasNoMovement() =
    incomeCents == 0L && expenseCents == 0L && pendingIncomeCents == 0L && pendingExpenseCents == 0L

internal class HomeViewModel(
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val institutionRepository: InstitutionRepository,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val appPreferences: AppPreferencesRepository,
    private val settleEntry: SettleEntryUseCase,
    private val ids: IdGenerator,
    private val messenger: Messenger<HomeMessage>,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
    syncAttention: Flow<Boolean> = emptyFlow(),
    private val alertsSupported: Boolean = false,
    private val unreadAlerts: Flow<Int> = emptyFlow(),
    private val alertPreferences: AlertPreferencesRepository? = null,
) : BaseViewModel(), UiState<HomeUiState>, UiEvent<HomeUiEvent>, HomeIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(HomeUiState(alertsSupported = alertsSupported))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<HomeUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null
    private var syncAttention = false
    private var unreadCount = 0
    private var unreadJob: Job? = null
    private var explanationShown = true

    init {
        observe()
        observeSyncAttention(syncAttention)
        observeUnreadAlerts()
        observeExplanation()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(HomeScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
        observeUnreadAlerts()
    }

    override fun entryAnimationShown() {
        _uiState.update { it.copy(animateEntry = false) }
    }

    override fun openSettings() = navigate(SettingsNavKey)

    override fun openNotifications() = navigate(NotificationsNavKey)

    override fun notificationsExplained() {
        explanationShown = true
        _uiState.update { it.copy(explanationShown = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { alertPreferences?.markExplanationShown() }
        }
    }

    override fun setHideValues(hidden: Boolean) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { appPreferences.setHideValues(hidden) }
        }
    }

    override fun openDay(day: Int) {
        val today = _uiState.value.today ?: return
        val month = today.yearMonth
        navigate(LedgerNavKey(day = LocalDate(month.year, month.month, day.coerceIn(1, month.numberOfDays))))
    }

    override fun openToResolve() = navigate(LedgerNavKey(filter = LedgerFilter.TO_RESOLVE))

    override fun openLedger() = navigate(LedgerNavKey())

    override fun openEntry(id: String) = navigate(TransactionDetailNavKey(id))

    override fun openAccount(accountId: String) = navigate(AccountDetailNavKey(accountId))

    override fun newAccount() = navigate(AccountEditNavKey())

    override fun openInsights() = navigate(InsightsNavKey)

    override fun openAccounts() {
        _uiEvent.emitEvent(HomeUiEvent.OpenTab(RootTabSlot.ACCOUNTS))
    }

    override fun launch() = navigate(TransactionEditNavKey(entryId = ids.newId()))

    private val settleMessages = SettleMessages(
        paid = HomeMessage.Paid,
        received = HomeMessage.Received,
        paidToday = HomeMessage.PaidToday,
        receivedToday = HomeMessage.ReceivedToday,
        pending = HomeMessage.Pending,
        failed = HomeMessage.Failed,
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

    private fun navigate(key: NavKey) {
        _uiEvent.emitEvent(HomeUiEvent.NavigateTo(NavigationModel(key)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger.observeUnlessSyncing(),
                    institutionRepository.observeByIspb(),
                    categories.observeAll(),
                    series.observeAll(),
                ) { ledger, institutionList, categoryList, seriesList ->
                    ledger?.let { stateOf(it, institutionList, categoryList, seriesList) }
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state ->
                _uiState.update {
                    state?.copy(
                        syncAttention = syncAttention,
                        alertsSupported = alertsSupported,
                        unreadAlerts = unreadCount,
                        explanationShown = explanationShown,
                        overduePayment = it.overduePayment,
                        animateEntry = it.animateEntry,
                    )?.refreshOverduePayment() ?: it.setLoading()
                }
            }
        }
    }

    private fun observeSyncAttention(attention: Flow<Boolean>) {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = attention) { current ->
                syncAttention = current
                _uiState.update { it.copy(syncAttention = current) }
            }
        }
    }

    private fun observeUnreadAlerts() {
        unreadJob?.cancel()
        unreadJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = unreadAlerts) { current ->
                unreadCount = current
                _uiState.update { it.copy(unreadAlerts = current) }
            }
        }
    }

    private fun observeExplanation() {
        val preferences = alertPreferences ?: return
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = preferences.explanationShown) { shown ->
                explanationShown = shown
                _uiState.update { it.copy(explanationShown = shown) }
            }
        }
    }

    private fun stateOf(
        ledger: Ledger,
        institutions: Map<String, Institution>,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
    ): HomeUiState {
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { account -> account.institutionIspb?.let(institutions::get)?.logoUrl },
        )
        val principal = ledger.principalCurrency
        val toResolve = ledger.toResolve()
        val summary = ledger.monthSummary()
        val freePerDay = ledger.freePerDay()
        val activeAccounts = ledger.accounts.filterNot { it.isArchived }
        val dues = toResolve.map { ledger.outcomeOf(it).due }
        val overdueCount = dues.count { it == EntryDue.OVERDUE }
        val todayCount = dues.count { it == EntryDue.TODAY }
        return HomeUiState(
            status = HomeStatus.Ready,
            today = ledger.today,
            hasAccounts = activeAccounts.isNotEmpty(),
            hasSomethingToNotify = activeAccounts.any { it.statementClosingDay != null } ||
                ledger.transactions.any { !ledger.isSettled(it) },
            currencyCode = principal,
            noPrincipalAccounts = activeAccounts.isNotEmpty() &&
                activeAccounts.none { it.currency == principal } &&
                summary.hasNoMovement(),
            otherCurrencies = ledger.otherCurrencyTotals().map { CurrencyAmount(it.currency, it.balanceCents) },
            toResolveTotals = ledger.toResolveTotals(),
            balanceCents = ledger.totalBalance(),
            incomeCents = summary.incomeCents,
            expenseCents = summary.expenseCents,
            pendingIncomeCents = summary.pendingIncomeCents,
            pendingExpenseCents = summary.pendingExpenseCents,
            freePerDayCents = freePerDay.cents,
            pace = paceOf(summary, freePerDay, ledger.averageSpendPerDay()),
            forecastResultCents = summary.forecastResultCents,
            daysLeft = ledger.daysLeftInMonth(),
            rulerLevels = ledger.dailySpendingShares().map { it / FULL_SHARE },
            dueDays = ledger.dueDays(),
            toResolve = toResolve.take(RESOLVE_LIMIT).zip(dues).map { (transaction, entryDue) ->
                val due = entryDue.toDueKind()
                ResolveItem(
                    entry = factory.create(transaction),
                    due = due,
                    dueDate = if (due == DueKind.Statement) transaction.date else ledger.dueDate(transaction),
                    statementMonth = transaction.countingMonth.takeIf { due == DueKind.Statement },
                )
            },
            toResolveCount = toResolve.size,
            overdueCount = overdueCount,
            todayCount = todayCount,
            laterCount = toResolve.size - overdueCount - todayCount,
            accounts = activeAccounts.sortedWith(
                compareBy({ it.currency != principal }, { it.currency }, { it.name.lowercase() }),
            ).map {
                val institution = it.institutionIspb?.let(institutions::get)
                HomeAccount(
                    id = it.id,
                    sigla = it.sigla,
                    name = it.name,
                    logoUrl = institution?.logoUrl,
                    institutionName = institution?.name,
                    balanceCents = ledger.balance(it.id),
                    forecastCents = ledger.forecastBalance(it.id),
                    includeInTotal = it.includeInTotal,
                    currencyCode = it.currency,
                )
            },
            recent = ledger.latestTransactions(RECENT_LIMIT).map(factory::create),
            topCategory = ledger.biggestSpending(categoryList)?.let { top ->
                TopCategory(categoryList.firstOrNull { it.id == top.categoryId }?.name, top.cents, top.percent)
            },
        )
    }

    private fun paceOf(summary: MonthSummary, freePerDay: FreePerDay, averageSpendPerDay: Long): Pace? = when {
        freePerDay.overspent -> Pace.Tight
        summary.incomeCents == 0L && summary.expenseCents == 0L -> null
        freePerDay.cents <= 0L -> Pace.Tight
        else -> Pace.of(freePerDay.cents, averageSpendPerDay)
    }

    private fun EntryDue?.toDueKind() = when (this) {
        EntryDue.OVERDUE -> DueKind.Overdue
        EntryDue.STATEMENT -> DueKind.Statement
        EntryDue.TODAY -> DueKind.Today
        EntryDue.UPCOMING, null -> DueKind.Upcoming
    }
}
