package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.toast.stillOverdueIn
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.EntryOutcome
import app.velor.core.domain.finance.rule.EntryState
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.rule.statementPositionOf
import app.velor.core.domain.finance.rule.followsStatement
import app.velor.core.domain.finance.rule.isPaidByHand
import app.velor.core.domain.finance.rule.outcomeOf
import app.velor.core.domain.finance.rule.seriesImpact
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.MoveInstallmentStatementUseCase
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SavedSeries
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.feature.transactions.presentation.ui.series.EditScopes
import app.velor.feature.transactions.presentation.ui.series.SeriesAction
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionDetailScreenAnalytic
import app.velor.feature.transactions.presentation.message.TransactionMessage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal class TransactionDetailViewModel(
    private val transactionId: String,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val institutions: InstitutionRepository,
    private val transactions: FinancialTransactionRepository,
    private val setSettled: SetTransactionSettledUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val deleteSeries: DeleteSeriesOccurrenceUseCase,
    private val stopSeries: StopSeriesRepeatingUseCase,
    private val undoSeries: UndoSeriesChangeUseCase,
    private val moveInstallment: MoveInstallmentStatementUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val statementMonthName: suspend (YearMonth, Boolean) -> String,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TransactionDetailUiState>, UiEvent<TransactionDetailUiEvent>,
    TransactionDetailIntentReceiver {

    private class Loaded(
        val entry: LedgerEntry,
        val impact: SeriesImpact?,
        val transfer: TransferAmounts?,
        val invoice: StatementInvoice?,
        val paidByHand: Boolean,
        val editScopes: EditScopes?,
        val outcome: EntryOutcome,
        val today: LocalDate,
    )

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TransactionDetailUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(TransactionDetailScreenAnalytic))
            }
        }
    }

    override fun closeHandled() {
        _uiState.update { it.copy(closed = false) }
    }

    override fun retry() {
        _uiState.update { it.copy(status = DetailStatus.Loading) }
        observe()
    }

    override fun openSync() {
        navigate(SyncNavKey)
    }

    override fun edit() {
        val state = _uiState.value
        if (state.locked) return
        val entry = state.entry ?: return
        when {
            entry.simple || entry.kind == LedgerEntryKind.Adjustment ->
                navigate(TransactionEditNavKey(transactionId = entry.id, entryId = ids.newId()))
            state.canChangeSeries -> {
                if (state.editScopes?.nextAvailable == false) {
                    navigate(
                        TransactionEditNavKey(
                            transactionId = entry.id,
                            entryId = ids.newId(),
                            seriesScope = SeriesEditScope.THIS_ONLY,
                        ),
                    )
                } else {
                    _uiState.update { it.copy(sheet = SeriesAction.Edit) }
                }
            }
        }
    }

    override fun moveStatement(direction: StatementDirection) {
        val state = _uiState.value
        val invoice = state.invoice ?: return
        val forward = direction == StatementDirection.NEXT
        if (state.locked || !(if (forward) invoice.canGoForward else invoice.canGoBack)) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                when (val result = moveInstallment(transactionId, direction)) {
                    is FinanceResult.Success -> {
                        val moved = result.value.write.upserts.first { it.id == transactionId }
                        val target = moved.countingMonth
                        val ledger = observeLedger().first()
                        val account = ledger.accounts.firstOrNull { it.id == moved.accountId }
                        val members = ledger.transactions.filter { it.seriesId == moved.seriesId }
                        val message = if (followsStatement(account, moved, isPaidByHand(members))) {
                            TransactionMessage.StatementMoved(
                                statementMonthName(target, target.year != clock.today().year),
                            )
                        } else {
                            TransactionMessage.TakenOffStatement
                        }
                        messenger.show(message, undo = { undoSeries(result.value) })
                        _uiState.update { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> messenger.show(
                        when (result.error) {
                            FinanceError.StatementMoveBlocked -> TransactionMessage.StatementMoveBlocked
                            FinanceError.StatementNotEnabled -> TransactionMessage.StatementOff
                            FinanceError.UnreadableRecords -> TransactionMessage.UnreadableRecords
                            else -> TransactionMessage.Failed
                        },
                    )
                }
            }
        }
    }

    override fun duplicate() {
        if (_uiState.value.locked) return
        val entry = _uiState.value.entry?.takeIf { it.simple || it.seriesId != null } ?: return
        navigate(TransactionEditNavKey(duplicateOfId = entry.id, entryId = ids.newId()))
    }

    override fun stopRepeating() {
        val state = _uiState.value
        if (state.locked || state.entry?.monthly != true || state.impact?.canStop != true) return
        _uiState.update { it.copy(sheet = SeriesAction.Stop) }
    }

    override fun dismissSheet() {
        _uiState.update { it.copy(sheet = null) }
    }

    override fun selectScope(scope: SeriesScope) {
        val state = _uiState.value
        val action = state.sheet ?: return
        val impact = state.impact ?: return
        val deleting = action == SeriesAction.Delete
        val blocked = when (scope) {
            SeriesScope.THIS_ONLY -> deleting && !impact.thisOnly
            SeriesScope.THIS_AND_NEXT -> deleting && impact.changeable == 0
            SeriesScope.WHOLE_SERIES -> !deleting
        }
        if (state.locked || blocked) return
        if (scope == SeriesScope.WHOLE_SERIES) {
            _uiState.update { it.copy(sheet = null, confirmDeleteAll = true) }
            return
        }
        _uiState.update { it.copy(sheet = null) }
        when (action) {
            SeriesAction.Edit -> navigate(
                TransactionEditNavKey(
                    transactionId = transactionId,
                    entryId = ids.newId(),
                    seriesScope = if (scope == SeriesScope.THIS_ONLY) {
                        SeriesEditScope.THIS_ONLY
                    } else {
                        SeriesEditScope.THIS_AND_NEXT
                    },
                ),
            )
            SeriesAction.Delete -> changeSeries(
                if (scope == SeriesScope.THIS_ONLY) TransactionMessage.Deleted else TransactionMessage.SeriesDeleted,
            ) { deleteSeries(transactionId, scope) }
            SeriesAction.Stop -> changeSeries(TransactionMessage.SeriesStopped) { stopSeries(transactionId) }
        }
    }

    override fun confirmDeleteAll() {
        val state = _uiState.value
        if (!state.confirmDeleteAll || state.locked) return
        _uiState.update { it.copy(confirmDeleteAll = false) }
        changeSeries(TransactionMessage.SeriesDeleted) { deleteSeries(transactionId, SeriesScope.WHOLE_SERIES) }
    }

    override fun dismissDeleteAll() {
        _uiState.update { it.copy(confirmDeleteAll = false) }
    }

    override fun togglePaid() {
        val state = _uiState.value
        val outcome = state.outcome ?: return
        val settle = outcome.state != EntryState.PAID && outcome.state != EntryState.ON_STATEMENT
        if (settle && !outcome.canPay) return
        changeSettled(settle)
    }

    override fun confirmOverduePayment(payment: OverduePayment) {
        if (_uiState.value.overduePayment == null) return
        dismissOverduePayment()
        changeSettled(settle = true, payment)
    }

    override fun dismissOverduePayment() {
        _uiState.update { it.copy(overduePayment = null) }
    }

    private fun changeSettled(settle: Boolean, payment: OverduePayment? = null) {
        val state = _uiState.value
        val entry = state.entry ?: return
        if (state.locked) return
        val onInvoice = state.outcome?.state == EntryState.ON_STATEMENT
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                when (val result = setSettled(transactionId, settle, payment)) {
                    is FinanceResult.Success -> {
                        val movedToToday = result.value.previous?.date != result.value.transaction.date
                        val income = entry.kind == LedgerEntryKind.Income
                        val message = when {
                            onInvoice -> TransactionMessage.TakenOffStatement
                            !settle -> TransactionMessage.MarkedPending
                            movedToToday && income -> TransactionMessage.MarkedReceivedToday
                            movedToToday -> TransactionMessage.MarkedPaidToday
                            income -> TransactionMessage.MarkedReceived
                            else -> TransactionMessage.MarkedPaid
                        }
                        messenger.show(message, undo = { undoSave(result.value) })
                        _uiState.update { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> when (result.error) {
                        FinanceError.PaymentDateRequired -> _uiState.update { it.copy(overduePayment = it.entry) }
                        FinanceError.NoChange -> Unit
                        else -> messenger.show(TransactionMessage.Failed)
                    }
                }
            }
        }
    }

    override fun delete() {
        val state = _uiState.value
        val entry = state.entry ?: return
        if (state.locked) return
        if (entry.seriesId != null) {
            if (state.canChangeSeries) _uiState.update { it.copy(sheet = SeriesAction.Delete) }
            return
        }
        if (!(entry.simple || entry.kind == LedgerEntryKind.Adjustment)) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                transactions.delete(transactionId, clock.now())
                messenger.show(TransactionMessage.Deleted, undo = { transactions.restore(transactionId, clock.now()) })
                _uiState.update { it.copy(closed = true, finished = true) }
            }
        }
    }

    private fun changeSeries(message: TransactionMessage, change: suspend () -> FinanceResult<SavedSeries>) {
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                when (val result = change()) {
                    is FinanceResult.Success -> {
                        messenger.show(message, undo = { undoSeries(result.value) })
                        _uiState.update { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> when (result.error) {
                        FinanceError.NoChange -> Unit
                        FinanceError.UnreadableRecords -> messenger.show(TransactionMessage.UnreadableRecords)
                        else -> messenger.show(TransactionMessage.Failed)
                    }
                }
            }
        }
    }

    private fun navigate(navKey: NavKey) {
        val navigation = NavigationModel(navKey, NavigationMode.REMOVE_CURRENT_SCREEN)
        _uiEvent.emitEvent(TransactionDetailUiEvent.NavigateTo(navigation))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                    institutions.observeLogos(),
                ) { ledger, cats, seriesList, logoByIspb ->
                    val transaction = ledger.transactions.firstOrNull { it.id == transactionId }
                    transaction?.let { tx ->
                        val transfer = transferAmountsOf(ledger, tx)
                        val owner = seriesList.firstOrNull { it.id == tx.seriesId }
                        val members = owner?.let { one -> ledger.transactions.filter { m -> m.seriesId == one.id } }
                            .orEmpty()
                        val factory = LedgerEntryFactory(
                            ledger,
                            cats,
                            seriesList,
                            logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
                        )
                        val entry = factory.create(tx)
                        Loaded(
                            entry = entry,
                            impact = owner?.let { seriesImpact(it, members, tx.id, ledger.accounts, ledger.today) },
                            transfer = transfer,
                            invoice = owner?.let { one -> invoiceOf(ledger, one, members, tx, entry) },
                            paidByHand = owner?.kind == SeriesKind.INSTALLMENT && isPaidByHand(members),
                            editScopes = owner?.let { one -> editScopesOf(one, members, tx, ledger) },
                            outcome = ledger.outcomeOf(tx),
                            today = ledger.today,
                        )
                    }
                }.flowOn(computation),
                onError = { _uiState.update { it.copy(status = DetailStatus.Error) } },
            ) { found ->
                _uiState.update {
                    if (found == null) {
                        if (it.locked) {
                            it
                        } else {
                            it.copy(
                                status = DetailStatus.NotFound,
                                entry = null,
                                impact = null,
                                transfer = null,
                                invoice = null,
                                editScopes = null,
                                outcome = null,
                                overduePayment = null,
                            )
                        }
                    } else {
                        it.copy(
                            status = DetailStatus.Ready,
                            entry = found.entry,
                            impact = found.impact,
                            transfer = found.transfer,
                            invoice = found.invoice,
                            paidByHand = found.paidByHand,
                            editScopes = found.editScopes,
                            outcome = found.outcome,
                            today = found.today,
                            overduePayment = it.overduePayment?.stillOverdueIn(listOf(found.entry)),
                        )
                    }
                }
            }
        }
    }

    private fun editScopesOf(
        series: TransactionSeries,
        members: List<FinancialTransaction>,
        target: FinancialTransaction,
        ledger: Ledger,
    ): EditScopes? {
        val reaches = seriesScopeReaches(series, members, target.id, ledger.accounts, ledger.today) ?: return null
        val only = reaches.firstOrNull { it.scope == SeriesScope.THIS_ONLY } ?: return null
        val next = reaches.firstOrNull { it.scope == SeriesScope.THIS_AND_NEXT } ?: return null
        return EditScopes(
            monthly = series.kind.isRecurring,
            total = series.installments ?: 0,
            onlyThis = only.changed.mapNotNull { it.installmentNumber }.toSet(),
            nextOnes = next.changed.mapNotNull { it.installmentNumber }.toSet(),
            nextAvailable = next.changed.any { it.id != target.id } || next.followsFuture,
        )
    }

    private fun invoiceOf(
        ledger: Ledger,
        series: TransactionSeries,
        members: List<FinancialTransaction>,
        transaction: FinancialTransaction,
        entry: LedgerEntry,
    ): StatementInvoice? {
        val account = ledger.accounts.firstOrNull { it.id == transaction.accountId }
        val position = statementPositionOf(series, members, transaction, account, clock.now())
            ?: return null
        return StatementInvoice(
            month = position.month,
            followsStatement = position.followsStatement,
            showYear = position.month.year != ledger.today.year,
            lastInstallment = entry.installmentNumber != null && entry.installmentNumber == entry.installmentCount,
            canGoBack = position.canGoBack,
            canGoForward = position.canGoForward,
        )
    }

    private fun transferAmountsOf(ledger: Ledger, transaction: FinancialTransaction): TransferAmounts? {
        if (transaction.type != TransactionType.TRANSFER) return null
        val origin = ledger.accounts.firstOrNull { it.id == transaction.accountId } ?: return null
        val destination = ledger.accounts.firstOrNull { it.id == transaction.counterAccountId } ?: return null
        if (origin.currency == destination.currency) return null
        return TransferAmounts(
            sentCents = -transaction.amountCents,
            sentCurrency = origin.currency,
            receivedCents = transaction.counterEffectCents,
            receivedCurrency = destination.currency,
        )
    }
}
