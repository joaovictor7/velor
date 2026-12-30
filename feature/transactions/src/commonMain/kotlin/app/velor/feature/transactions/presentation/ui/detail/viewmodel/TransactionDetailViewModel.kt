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
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeLogos
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.EntryOutcome
import app.velor.core.domain.finance.rule.EntryState
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.offStatementDate
import app.velor.core.domain.finance.rule.outcomeOf
import app.velor.core.domain.finance.rule.seriesImpact
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.ReturnToStatementUseCase
import app.velor.core.domain.finance.usecase.SavedSeries
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

internal class TransactionDetailViewModel(
    private var transactionId: String,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val institutions: InstitutionRepository,
    private val observeTags: ObserveTagsUseCase,
    private val transactions: FinancialTransactionRepository,
    private val setSettled: SetTransactionSettledUseCase,
    private val putBackOnStatement: ReturnToStatementUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val deleteSeries: DeleteSeriesOccurrenceUseCase,
    private val stopSeries: StopSeriesRepeatingUseCase,
    private val undoSeries: UndoSeriesChangeUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TransactionDetailUiState>, UiEvent<TransactionDetailUiEvent>,
    TransactionDetailIntentReceiver {

    private class Loaded(
        val entry: LedgerEntry,
        val tags: List<Tag>,
        val impact: SeriesImpact?,
        val transfer: TransferAmounts?,
        val paidByHand: Boolean,
        val outcome: EntryOutcome,
        val offStatement: Boolean,
        val today: LocalDate,
    )

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TransactionDetailUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null
    private var docked = false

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

    override fun show(id: String, docked: Boolean) {
        this.docked = docked
        if (id == transactionId && !_uiState.value.finished) return
        transactionId = id
        _uiState.value = TransactionDetailUiState()
        observe()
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

    override fun openTag(tagId: String) {
        if (_uiState.value.locked) return
        navigate(TagReportNavKey(tagId))
    }

    override fun edit() {
        val state = _uiState.value
        if (state.locked) return
        val entry = state.entry ?: return
        when {
            entry.simple || entry.kind == LedgerEntryKind.Adjustment ->
                navigate(TransactionEditNavKey(transactionId = entry.id, entryId = ids.newId()))
            state.canChangeSeries ->
                navigate(TransactionEditNavKey(transactionId = entry.id, entryId = ids.newId(), editsSeries = true))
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
            SeriesScope.THIS_AND_PREVIOUS -> true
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
            SeriesAction.Delete -> changeSeries(
                if (scope == SeriesScope.THIS_ONLY) TransactionMessage.Deleted else TransactionMessage.SeriesDeleted,
            ) { deleteSeries(it, scope) }
            SeriesAction.Stop ->
                changeSeries(TransactionMessage.SeriesStopped, keepsPane = true) { stopSeries(it) }
        }
    }

    override fun confirmDeleteAll() {
        val state = _uiState.value
        if (!state.confirmDeleteAll || state.locked) return
        _uiState.update { it.copy(confirmDeleteAll = false) }
        changeSeries(TransactionMessage.SeriesDeleted) { deleteSeries(it, SeriesScope.WHOLE_SERIES) }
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
        val id = transactionId
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { updateShown(id) { it.copy(busy = false) } },
            ) {
                when (val result = setSettled(id, settle, payment)) {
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
                        if (!docked) updateShown(id) { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> when (result.error) {
                        FinanceError.PaymentDateRequired -> updateShown(id) { it.copy(overduePayment = it.entry) }
                        FinanceError.NoChange -> Unit
                        else -> messenger.show(TransactionMessage.Failed)
                    }
                }
            }
        }
    }

    override fun returnToStatement() {
        val state = _uiState.value
        if (!state.offStatement || state.locked) return
        val id = transactionId
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { updateShown(id) { it.copy(busy = false) } },
            ) {
                when (val result = putBackOnStatement(id)) {
                    is FinanceResult.Success -> {
                        val message = if (result.value.onStatement) {
                            TransactionMessage.BackOnStatementPaid
                        } else {
                            TransactionMessage.BackOnStatementAwaiting
                        }
                        messenger.show(message, undo = { undoSave(result.value.saved) })
                        if (!docked) updateShown(id) { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> when (result.error) {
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
        val id = transactionId
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { updateShown(id) { it.copy(busy = false) } },
            ) {
                transactions.delete(id, clock.now())
                messenger.show(TransactionMessage.Deleted, undo = { transactions.restore(id, clock.now()) })
                updateShown(id) { it.copy(closed = true, finished = true) }
            }
        }
    }

    private fun updateShown(id: String, change: (TransactionDetailUiState) -> TransactionDetailUiState) {
        if (id == transactionId) _uiState.update(change)
    }

    private fun changeSeries(
        message: TransactionMessage,
        keepsPane: Boolean = false,
        change: suspend (String) -> FinanceResult<SavedSeries>,
    ) {
        val id = transactionId
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { updateShown(id) { it.copy(busy = false) } },
            ) {
                when (val result = change(id)) {
                    is FinanceResult.Success -> {
                        messenger.show(message, undo = { undoSeries(result.value) })
                        if (!(keepsPane && docked)) updateShown(id) { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure -> when (result.error) {
                        FinanceError.NoChange -> Unit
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
        val id = transactionId
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                    institutions.observeLogos(),
                    observeTags(),
                ) { ledger, cats, seriesList, logoByIspb, tags ->
                    val transaction = ledger.transactions.firstOrNull { it.id == id }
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
                            tags = tags.filter { it.id in tx.tagIds },
                            impact = owner?.let { seriesImpact(it, members, tx.id, ledger.accounts, ledger.today) },
                            transfer = transfer,
                            paidByHand = owner?.autoSettle == false,
                            outcome = ledger.outcomeOf(tx),
                            offStatement = offStatementDate(
                                tx,
                                owner,
                                ledger.accounts.firstOrNull { it.id == tx.accountId },
                            ) != null,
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
                                tags = emptyList(),
                                impact = null,
                                transfer = null,
                                outcome = null,
                                offStatement = false,
                                overduePayment = null,
                                sheet = null,
                                confirmDeleteAll = false,
                            )
                        }
                    } else {
                        it.copy(
                            status = DetailStatus.Ready,
                            entry = found.entry,
                            tags = found.tags,
                            impact = found.impact,
                            transfer = found.transfer,
                            paidByHand = found.paidByHand,
                            outcome = found.outcome,
                            offStatement = found.offStatement,
                            today = found.today,
                            overduePayment = it.overduePayment?.stillOverdueIn(listOf(found.entry)),
                        )
                    }
                }
            }
        }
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
