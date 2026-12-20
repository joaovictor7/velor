package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.byIspb
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.rule.listedInMonth
import app.velor.core.domain.finance.rule.statementGroup
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountDetailScreenAnalytic
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.mapper.toItem
import app.velor.feature.accounts.presentation.message.AccountMessage
import app.velor.core.common.messaging.Messenger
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
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal class AccountDetailViewModel(
    private val accountId: String,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val institutionRepository: InstitutionRepository,
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val deleteAccount: DeleteAccountUseCase,
    private val adjustAccountBalance: AdjustAccountBalanceUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val settleEntry: SettleEntryUseCase,
    private val ids: IdGenerator,
    private val messenger: Messenger<AccountMessage>,
    private val clock: FinanceClock,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountDetailUiState>, UiEvent<AccountDetailUiEvent>, AccountDetailIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountDetailUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<AccountDetailUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val institutions = MutableStateFlow<Map<String, Institution>>(emptyMap())

    private var observeJob: Job? = null

    private class Snapshot(
        val item: AccountItem?,
        val hasTransactions: Boolean,
        val canTransfer: Boolean,
        val forecastDate: LocalDate,
        val month: YearMonth,
        val monthResultCents: Long,
        val monthEntries: List<LedgerEntry>,
        val groupEntries: List<LedgerEntry>,
        val groupPurchaseMonth: YearMonth?,
        val groupTotalCents: Long?,
    )

    init {
        observeInstitutions()
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(AccountDetailScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun edit() {
        _uiEvent.emitEvent(AccountDetailUiEvent.NavigateTo(NavigationModel(AccountEditNavKey(accountId))))
    }

    override fun launch() {
        val key = TransactionEditNavKey(accountId = accountId, entryId = ids.newId())
        _uiEvent.emitEvent(AccountDetailUiEvent.NavigateTo(NavigationModel(key)))
    }

    override fun transfer() {
        val key = TransactionEditNavKey(
            accountId = accountId,
            kind = TransactionEntryKind.TRANSFER,
            entryId = ids.newId(),
        )
        _uiEvent.emitEvent(AccountDetailUiEvent.NavigateTo(NavigationModel(key)))
    }

    override fun openEntry(id: String) {
        _uiEvent.emitEvent(AccountDetailUiEvent.NavigateTo(NavigationModel(TransactionDetailNavKey(id))))
    }

    override fun payEntry(id: String) = settle(id, paid = true)

    override fun markEntryPending(id: String) = settle(id, paid = false)

    private fun settle(id: String, paid: Boolean) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { messenger.show(AccountMessage.Failed) }) {
                when (val outcome = settleEntry(id, paid)) {
                    is SettleEntryUseCase.Outcome.Paid ->
                        messenger.show(if (outcome.income) AccountMessage.EntryReceived else AccountMessage.EntryPaid, undo = outcome.undo)
                    is SettleEntryUseCase.Outcome.MarkedPending -> messenger.show(AccountMessage.EntryPending, undo = outcome.undo)
                    SettleEntryUseCase.Outcome.Failed -> messenger.show(AccountMessage.Failed)
                    SettleEntryUseCase.Outcome.InProgress, SettleEntryUseCase.Outcome.Unchanged -> Unit
                }
            }
        }
    }

    override fun openAdjust() {
        _uiState.update { state ->
            val balance = state.account?.balanceCents ?: return@update state
            state.copy(
                adjust = AdjustState(
                    input = AmountInput.prefilled(balance),
                    currentBalanceCents = balance,
                    differenceCents = 0L,
                ),
            )
        }
    }

    override fun dismissAdjust() {
        _uiState.update { it.copy(adjust = null) }
    }

    override fun pressAdjustKey(key: AmountKey) {
        _uiState.update { state ->
            val adjust = state.adjust ?: return@update state
            val input = adjust.input.press(key)
            state.copy(adjust = adjust.copy(input = input, differenceCents = input.cents - adjust.currentBalanceCents))
        }
    }

    override fun confirmAdjust() {
        val adjust = _uiState.value.adjust ?: return
        if (adjust.saving || adjust.differenceCents == 0L) return
        setAdjustSaving(true)
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = {
                    setAdjustSaving(false)
                    messenger.show(AccountMessage.Failed)
                },
            ) {
                when (val result = adjustAccountBalance(accountId, adjust.input.cents)) {
                    is FinanceResult.Success -> {
                        _uiState.update { it.copy(adjust = null) }
                        val adjustmentId = result.value.id
                        messenger.show(
                            AccountMessage.BalanceAdjusted,
                            undo = { transactions.delete(adjustmentId, clock.now()) },
                        )
                    }
                    is FinanceResult.Failure -> {
                        if (result.error == FinanceError.NoBalanceDifference) {
                            _uiState.update { it.copy(adjust = null) }
                        } else {
                            setAdjustSaving(false)
                        }
                    }
                }
            }
        }
    }

    override fun toggleArchive() {
        if (_uiState.value.busy) return
        _uiState.update { it.setBusy(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(AccountMessage.Failed) },
                onCompletion = { _uiState.update { it.setBusy(false) } },
            ) {
                val stored = accounts.get(accountId) ?: return@runAsyncTask
                val now = clock.now()
                val archive = !stored.isArchived
                accounts.upsert(stored.copy(archivedAt = if (archive) now else null, updatedAt = now))
                val undo: suspend () -> Unit = {
                    accounts.get(accountId)?.let { current ->
                        accounts.upsert(current.copy(archivedAt = stored.archivedAt, updatedAt = clock.now()))
                    }
                }
                messenger.show(if (archive) AccountMessage.Archived else AccountMessage.Unarchived, undo)
            }
        }
    }

    override fun requestDelete() {
        if (_uiState.value.hasTransactions) return
        _uiState.update { it.setDeleteConfirmVisible(true) }
    }

    override fun dismissDelete() {
        _uiState.update { it.setDeleteConfirmVisible(false) }
    }

    override fun confirmDelete() {
        if (_uiState.value.busy) return
        _uiState.update { it.setDeleteConfirmVisible(false).setBusy(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(AccountMessage.Failed) },
                onCompletion = { _uiState.update { it.setBusy(false) } },
            ) {
                if (deleteAccount(accountId)) {
                    messenger.show(AccountMessage.Deleted) { accounts.restore(accountId, clock.now()) }
                    _uiState.update { it.copy(closed = true) }
                } else {
                    messenger.show(AccountMessage.DeleteBlocked)
                }
            }
        }
    }

    private fun observeInstitutions() {
        viewModelScope.launch {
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
                ) { ledger, byIspb, categoryList, seriesList ->
                    snapshotOf(ledger, byIspb, categoryList, seriesList)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { snapshot -> _uiState.update { it.withSnapshot(snapshot) } }
        }
    }

    private fun snapshotOf(
        ledger: Ledger,
        institutions: Map<String, Institution>,
        categoryList: List<Category>,
        seriesList: List<TransactionSeries>,
    ): Snapshot {
        val account = ledger.accounts.firstOrNull { it.id == accountId }
        val month = ledger.today.yearMonth
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { it.institutionIspb?.let(institutions::get)?.logoUrl },
        )
        val group = ledger.statementGroup(month, StatementFilter.ALL, accountId = accountId)
        val groupIds = group?.transactions?.map { it.id }?.toSet().orEmpty()
        val monthEntries = ledger.transactions
            .filter {
                (it.accountId == accountId || it.counterAccountId == accountId) &&
                    it.listedInMonth(month) && it.id !in groupIds
            }
            .sortedWith(
                compareByDescending<FinancialTransaction> { it.date }
                    .thenByDescending { it.createdAt }
                    .thenBy { it.id },
            )
            .map { factory.create(it, perspectiveAccountId = accountId) }
        return Snapshot(
            month = month,
            monthResultCents = ledger.accountMonthSummary(accountId, month).resultCents,
            monthEntries = monthEntries,
            groupEntries = group?.transactions.orEmpty()
                .map { factory.create(it, perspectiveAccountId = accountId) },
            groupPurchaseMonth = group?.purchaseMonth,
            groupTotalCents = group?.let(ledger::accountGroupTotal),
            item = account?.toItem(ledger, institutions),
            hasTransactions = ledger.transactions.any { it.accountId == accountId || it.counterAccountId == accountId },
            canTransfer = ledger.accounts.count { !it.isArchived } >= 2,
            forecastDate = ledger.today.yearMonth.lastDay,
        )
    }

    private fun AccountDetailUiState.withSnapshot(snapshot: Snapshot): AccountDetailUiState {
        val item = snapshot.item ?: return copy(status = DetailStatus.NotFound, account = null, adjust = null)
        return copy(
            status = DetailStatus.Ready,
            account = item,
            forecastDate = snapshot.forecastDate,
            month = snapshot.month,
            monthResultCents = snapshot.monthResultCents,
            monthEntries = snapshot.monthEntries,
            groupEntries = snapshot.groupEntries,
            groupPurchaseMonth = snapshot.groupPurchaseMonth,
            groupTotalCents = snapshot.groupTotalCents,
            hasTransactions = snapshot.hasTransactions,
            canTransfer = snapshot.canTransfer,
            adjust = adjust?.copy(
                currentBalanceCents = item.balanceCents,
                differenceCents = adjust.input.cents - item.balanceCents,
            ),
        )
    }

    private fun setAdjustSaving(saving: Boolean) {
        _uiState.update { state -> state.copy(adjust = state.adjust?.copy(saving = saving)) }
    }
}
