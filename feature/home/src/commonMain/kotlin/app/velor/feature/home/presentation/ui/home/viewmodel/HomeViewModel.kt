package app.velor.feature.home.presentation.ui.home.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.byIspb
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.FreePerDay
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.MonthSummary
import app.velor.core.domain.finance.rule.biggestSpending
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.dailySpendingShares
import app.velor.core.domain.finance.rule.dueDays
import app.velor.core.domain.finance.rule.dueDate
import app.velor.core.domain.finance.rule.isOverdue
import app.velor.core.domain.finance.rule.latestTransactions
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.PayEntryUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
    private val markPaid: PayEntryUseCase,
    private val ids: IdGenerator,
    private val messenger: Messenger<HomeMessage>,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<HomeUiState>, UiEvent<HomeUiEvent>, HomeIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(HomeUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<HomeUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val institutions = MutableStateFlow<Map<String, Institution>>(emptyMap())
    private var observeJob: Job? = null
    private var institutionsJob: Job? = null

    init {
        observeInstitutions()
        observe()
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
        observeInstitutions()
        observe()
    }

    override fun openSettings() = navigate(SettingsNavKey)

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

    override fun payEntry(id: String) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { messenger.show(HomeMessage.Failed) }) {
                when (val outcome = markPaid(id)) {
                    is PayEntryUseCase.Outcome.Paid ->
                        messenger.show(
                            if (outcome.income) HomeMessage.Received else HomeMessage.Paid,
                            undo = outcome.undo,
                        )
                    PayEntryUseCase.Outcome.Failed -> messenger.show(HomeMessage.Failed)
                    PayEntryUseCase.Outcome.InProgress, PayEntryUseCase.Outcome.Unchanged -> Unit
                }
            }
        }
    }

    private fun navigate(key: NavKey) {
        _uiEvent.emitEvent(HomeUiEvent.NavigateTo(NavigationModel(key)))
    }

    private fun observeInstitutions() {
        institutionsJob?.cancel()
        institutionsJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = institutionRepository.observeCatalog().map { it.byIspb() }.flowOn(computation),
                onError = {},
            ) { institutions.value = it }
        }
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    institutions,
                    categories.observeAll(),
                    series.observeAll(),
                ) { ledger, institutionList, categoryList, seriesList ->
                    stateOf(ledger, institutionList, categoryList, seriesList)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state -> _uiState.value = state }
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
        fun entryOf(transaction: FinancialTransaction): LedgerEntry = factory.create(transaction).let { entry ->
            val pending = entry.status == LedgerEntryStatus.Pending || entry.status == LedgerEntryStatus.Overdue
            if (transaction.onNextStatement && pending) {
                val overdue = ledger.isOverdue(transaction)
                entry.copy(
                    status = if (overdue) LedgerEntryStatus.Overdue else LedgerEntryStatus.Pending,
                    dueToday = false,
                )
            } else {
                entry
            }
        }
        val toResolve = ledger.toResolve()
        val summary = ledger.monthSummary()
        val freePerDay = ledger.freePerDay()
        val activeAccounts = ledger.accounts.filterNot { it.isArchived }
        val overdueCount = toResolve.count { ledger.isOverdue(it) }
        val todayCount = toResolve.count { !it.onNextStatement && it.dueDate == ledger.today }
        return HomeUiState(
            status = HomeStatus.Ready,
            today = ledger.today,
            hasAccounts = activeAccounts.isNotEmpty(),
            currencyCode = principal,
            noPrincipalAccounts = activeAccounts.isNotEmpty() &&
                activeAccounts.none { it.currency == principal } &&
                summary.hasNoMovement(),
            otherCurrencies = ledger.otherCurrencyTotals().map {
                CurrencyAmount(cents = it.balanceCents, currencyCode = it.currency)
            },
            toResolveTotals = ledger.toResolveTotals().map {
                CurrencyAmount(cents = it.cents, currencyCode = it.currency)
            },
            balanceCents = ledger.totalBalance(),
            incomeCents = summary.incomeCents,
            expenseCents = summary.expenseCents,
            pendingIncomeCents = summary.pendingIncomeCents,
            pendingExpenseCents = summary.pendingExpenseCents,
            freePerDayCents = freePerDay.cents,
            overspent = freePerDay.overspent,
            pace = paceOf(summary, freePerDay, ledger.averageSpendPerDay()),
            forecastResultCents = summary.forecastResultCents,
            daysLeft = ledger.daysLeftInMonth(),
            rulerLevels = ledger.dailySpendingShares().map { it / FULL_SHARE },
            dueDays = ledger.dueDays(),
            toResolve = toResolve.take(RESOLVE_LIMIT).map {
                val due = dueOf(ledger, it)
                ResolveItem(
                    entry = entryOf(it),
                    due = due,
                    dueDate = if (due == DueKind.Statement) it.date else it.dueDate,
                    statementMonth = it.countingMonth.takeIf { due == DueKind.Statement },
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
            recent = ledger.latestTransactions(RECENT_LIMIT).map(::entryOf),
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

    private fun dueOf(ledger: Ledger, transaction: FinancialTransaction) = when {
        ledger.isOverdue(transaction) -> DueKind.Overdue
        transaction.onNextStatement -> DueKind.Statement
        transaction.dueDate == ledger.today -> DueKind.Today
        else -> DueKind.Upcoming
    }
}
