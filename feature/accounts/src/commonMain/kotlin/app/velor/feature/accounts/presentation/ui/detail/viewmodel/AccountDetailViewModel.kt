package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import kotlinx.datetime.plus
import kotlinx.datetime.minus
import kotlinx.datetime.DateTimeUnit
import app.velor.core.domain.finance.rule.accountMonthInstallments
import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.designsystem.component.toast.SettleMessages
import app.velor.core.designsystem.component.toast.settleWithMessage
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeByIspb
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.rule.accountMonthEntries
import app.velor.core.domain.finance.rule.statementGroup
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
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
    private val transactions: FinancialTransactionRepository,
    private val archiveAccount: ArchiveAccountUseCase,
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

    private var observeJob: Job? = null

    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    private class Snapshot(
        val item: AccountItem?,
        val canTransfer: Boolean,
        val forecastDate: LocalDate,
        val today: LocalDate,
        val month: YearMonth,
        val monthResultCents: Long,
        val monthEntries: List<LedgerEntry>,
        val installments: MonthInstallments?,
        val groupEntries: List<LedgerEntry>,
        val groupPurchaseMonth: YearMonth?,
        val groupTotalCents: Long?,
    )

    init {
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

    override fun previousMonth() = selectMonth(shownMonth().minus(1, DateTimeUnit.MONTH))

    override fun nextMonth() = selectMonth(shownMonth().plus(1, DateTimeUnit.MONTH))

    override fun selectMonth(month: YearMonth) {
        selectedMonth.value = month
    }

    private fun shownMonth() = selectedMonth.value ?: clock.today().yearMonth

    private val settleMessages = SettleMessages(
        paid = AccountMessage.EntryPaid,
        received = AccountMessage.EntryReceived,
        paidToday = AccountMessage.EntryPaidToday,
        receivedToday = AccountMessage.EntryReceivedToday,
        pending = AccountMessage.EntryPending,
        failed = AccountMessage.Failed,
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
                when (val outcome = archiveAccount(accountId)) {
                    is ArchiveAccountUseCase.Outcome.Archived ->
                        messenger.show(AccountMessage.Archived, outcome.undo)
                    is ArchiveAccountUseCase.Outcome.Unarchived ->
                        messenger.show(AccountMessage.Unarchived, outcome.undo)
                    ArchiveAccountUseCase.Outcome.NotFound -> Unit
                }
            }
        }
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    institutionRepository.observeByIspb(),
                    categories.observeAll(),
                    series.observeAll(),
                    selectedMonth,
                ) { ledger, byIspb, categoryList, seriesList, chosenMonth ->
                    snapshotOf(ledger, byIspb, categoryList, seriesList, chosenMonth)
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
        chosenMonth: YearMonth?,
    ): Snapshot {
        val account = ledger.accounts.firstOrNull { it.id == accountId }
        val currentMonth = ledger.today.yearMonth
        val month = chosenMonth ?: currentMonth
        val installments = ledger.accountMonthInstallments(accountId, month)
        val factory = LedgerEntryFactory(
            ledger,
            categoryList,
            seriesList,
            logoOf = { it.institutionIspb?.let(institutions::get)?.logoUrl },
            shownMonth = month,
        )
        val group = ledger.statementGroup(month, StatementFilter.ALL, accountId = accountId)
        val monthEntries = ledger.accountMonthEntries(accountId, month)
            .map { factory.create(it, perspectiveAccountId = accountId) }
        return Snapshot(
            month = month,
            monthResultCents = ledger.accountMonthSummary(accountId, currentMonth).resultCents,
            monthEntries = monthEntries,
            installments = installments.takeIf { account?.settleInstallmentsFrom != null && it.isNotEmpty() }?.let {
                MonthInstallments(
                    count = it.size,
                    totalCents = -it.sumOf { entry -> entry.amountCents },
                    onStatement = account?.statementClosingDay != null,
                )
            },
            groupEntries = group?.transactions.orEmpty()
                .map { factory.create(it, perspectiveAccountId = accountId) },
            groupPurchaseMonth = group?.purchaseMonth,
            groupTotalCents = group?.let(ledger::accountGroupTotal),
            item = account?.toItem(ledger, institutions),
            canTransfer = ledger.accounts.count { !it.isArchived } >= 2,
            forecastDate = ledger.today.yearMonth.lastDay,
            today = ledger.today,
        )
    }

    private fun AccountDetailUiState.withSnapshot(snapshot: Snapshot): AccountDetailUiState {
        val item = snapshot.item ?: return copy(
            status = DetailStatus.NotFound,
            account = null,
            adjust = null,
            overduePayment = null,
        )
        return copy(
            status = DetailStatus.Ready,
            account = item,
            forecastDate = snapshot.forecastDate,
            month = snapshot.month,
            monthResultCents = snapshot.monthResultCents,
            monthEntries = snapshot.monthEntries,
            installments = snapshot.installments,
            groupEntries = snapshot.groupEntries,
            groupPurchaseMonth = snapshot.groupPurchaseMonth,
            groupTotalCents = snapshot.groupTotalCents,
            canTransfer = snapshot.canTransfer,
            adjust = adjust?.copy(
                currentBalanceCents = item.balanceCents,
                differenceCents = adjust.input.cents - item.balanceCents,
            ),
            today = snapshot.today,
        ).refreshOverduePayment()
    }

    private fun setAdjustSaving(saving: Boolean) {
        _uiState.update { state -> state.copy(adjust = state.adjust?.copy(saving = saving)) }
    }
}
