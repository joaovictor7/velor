package app.velor.feature.home.presentation.ui.home.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.dailySpendingShares
import app.velor.core.domain.finance.rule.dueDays
import app.velor.core.domain.finance.rule.latestTransactions
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

private const val RESOLVE_LIMIT = 3
private const val RECENT_LIMIT = 5
private const val FULL_SHARE = 100f

internal class HomeViewModel(
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val institutionRepository: InstitutionRepository,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val appPreferences: AppPreferencesRepository,
    private val setSettled: SetTransactionSettledUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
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

    private var observeJob: Job? = null
    private val paying = mutableSetOf<String>()

    init {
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

    override fun launch() = navigate(TransactionEditNavKey(entryId = ids.newId()))

    override fun payEntry(id: String) {
        if (!paying.add(id)) return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(HomeMessage.Failed) },
                onCompletion = { paying.remove(id) },
            ) {
                when (val result = setSettled(id, true)) {
                    is FinanceResult.Success -> {
                        val message = if (result.value.transaction.type == TransactionType.INCOME) {
                            HomeMessage.Received
                        } else {
                            HomeMessage.Paid
                        }
                        messenger.show(message, undo = { undoSave(result.value) })
                    }
                    is FinanceResult.Failure ->
                        if (result.error != FinanceError.NoChange) messenger.show(HomeMessage.Failed)
                }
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
                    observeLedger(),
                    institutionRepository.observeCatalog(),
                    categories.observeAll(),
                    series.observeAll(),
                ) { ledger, catalog, categoryList, seriesList ->
                    stateOf(ledger, catalog, categoryList, seriesList)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state -> _uiState.value = state }
        }
    }

    private fun stateOf(
        ledger: Ledger,
        catalog: InstitutionCatalog,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
    ): HomeUiState {
        val factory = LedgerEntryFactory(ledger, categoryList, seriesList)
        val toResolve = ledger.toResolve()
        val summary = ledger.monthSummary()
        val freePerDay = ledger.freePerDay()
        val institutions = (catalog as? InstitutionCatalog.Available)?.institutions.orEmpty().associateBy { it.ispb }
        val activeAccounts = ledger.accounts.filterNot { it.isArchived }
        return HomeUiState(
            status = HomeStatus.Ready,
            today = ledger.today,
            hasAccounts = activeAccounts.isNotEmpty(),
            balanceCents = ledger.totalBalance(),
            incomeCents = summary.incomeCents,
            expenseCents = summary.expenseCents,
            freePerDayCents = freePerDay.cents,
            overspent = freePerDay.overspent,
            forecastResultCents = summary.forecastResultCents,
            daysLeft = ledger.daysLeftInMonth(),
            rulerLevels = ledger.dailySpendingShares().map { it / FULL_SHARE },
            dueDays = ledger.dueDays(),
            toResolve = toResolve.take(RESOLVE_LIMIT).map {
                val entry = factory.create(it)
                ResolveItem(entry, dueOf(entry.status, entry.date, ledger.today))
            },
            toResolveCount = toResolve.size,
            accounts = activeAccounts.sortedBy { it.name.lowercase() }.map {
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
                )
            },
            recent = ledger.latestTransactions(RECENT_LIMIT).map { factory.create(it) },
        )
    }

    private fun dueOf(status: LedgerEntryStatus, date: LocalDate, today: LocalDate) = when {
        status == LedgerEntryStatus.Overdue -> DueKind.Overdue
        date == today -> DueKind.Today
        else -> DueKind.Upcoming
    }
}
