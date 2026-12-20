package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.logosByIspb
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.SeriesImpact
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.countingMonth
import app.velor.core.domain.finance.rule.dueDate
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.rule.statementMoveAvailability
import app.velor.core.domain.finance.rule.seriesImpact
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.MoveInstallmentStatementUseCase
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
import app.velor.core.router.model.NavigationModel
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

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
        val editScopes: EditScopes?,
        val canPayAhead: Boolean,
    )

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TransactionDetailUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private val logos = MutableStateFlow<Map<String, String>>(emptyMap())
    private var observeJob: Job? = null
    private var logosJob: Job? = null

    init {
        observeLogos()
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
        observeLogos()
        observe()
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
                        val account = observeLedger().first().accounts.firstOrNull { it.id == moved.accountId }
                        val message = if (isOnStatement(account, moved)) {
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
        val entry = state.entry ?: return
        if (state.locked) return
        val onInvoice = entry.status == LedgerEntryStatus.OnInvoice
        val paid = entry.status == LedgerEntryStatus.Settled || entry.status == LedgerEntryStatus.NextInvoicePaid
        val settle = !paid && !onInvoice
        val payable = entry.canPay || (entry.status == LedgerEntryStatus.NextInvoice && state.canPayAhead)
        if (settle && !payable) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                when (val result = setSettled(transactionId, settle)) {
                    is FinanceResult.Success -> {
                        val message = when {
                            onInvoice -> TransactionMessage.TakenOffStatement
                            !settle -> TransactionMessage.MarkedPending
                            entry.kind == LedgerEntryKind.Income -> TransactionMessage.MarkedReceived
                            else -> TransactionMessage.MarkedPaid
                        }
                        messenger.show(message, undo = { undoSave(result.value) })
                        _uiState.update { it.copy(closed = true, finished = true) }
                    }
                    is FinanceResult.Failure ->
                        if (result.error != FinanceError.NoChange) messenger.show(TransactionMessage.Failed)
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
                    is FinanceResult.Failure ->
                        if (result.error != FinanceError.NoChange) messenger.show(TransactionMessage.Failed)
                }
            }
        }
    }

    private fun navigate(navKey: NavKey) {
        _uiEvent.emitEvent(TransactionDetailUiEvent.NavigateTo(NavigationModel(navKey)))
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
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                    logos,
                ) { ledger, cats, seriesList, logoByIspb ->
                    val transaction = ledger.transactions.firstOrNull { it.id == transactionId }
                    transaction?.let {
                        val transfer = transferAmountsOf(ledger, it)
                        val impact = seriesList.firstOrNull { series -> series.id == it.seriesId }?.let { series ->
                            val members = ledger.transactions.filter { member -> member.seriesId == series.id }
                            seriesImpact(series, members, it.id, ledger.accounts, ledger.today)
                        }
                        val factory = LedgerEntryFactory(
                            ledger,
                            cats,
                            seriesList,
                            logoOf = { account -> account.institutionIspb?.let(logoByIspb::get) },
                        )
                        val entry = factory.create(it)
                        val scopes = seriesList.firstOrNull { series -> series.id == it.seriesId }?.let { series ->
                            val members = ledger.transactions.filter { member -> member.seriesId == series.id }
                            editScopesOf(series, members, it, ledger)
                        }
                        Loaded(
                            entry = entry,
                            impact = impact,
                            transfer = transfer,
                            invoice = invoiceOf(ledger, seriesList, it, entry),
                            editScopes = scopes,
                            canPayAhead = canSettleEntry(it.date, ledger.today),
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
                                canPayAhead = false,
                            )
                        }
                    } else {
                        it.copy(
                            status = DetailStatus.Ready,
                            entry = found.entry,
                            impact = found.impact,
                            transfer = found.transfer,
                            invoice = found.invoice,
                            editScopes = found.editScopes,
                            canPayAhead = found.canPayAhead,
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
            monthly = series.kind == SeriesKind.MONTHLY,
            total = series.installments ?: 0,
            onlyThis = only.changed.mapNotNull { it.installmentNumber }.toSet(),
            nextOnes = next.changed.mapNotNull { it.installmentNumber }.toSet(),
            nextAvailable = next.changed.any { it.id != target.id } || next.followsFuture,
        )
    }

    private fun invoiceOf(
        ledger: Ledger,
        seriesList: List<TransactionSeries>,
        transaction: FinancialTransaction,
        entry: LedgerEntry,
    ): StatementInvoice? {
        val series = seriesList.firstOrNull { it.id == transaction.seriesId && it.kind == SeriesKind.INSTALLMENT }
            ?: return null
        val account = ledger.accounts.firstOrNull { it.id == transaction.accountId }
        val settleFrom = account?.settleInstallmentsFrom?.yearMonth
        if (settleFrom == null && !transaction.onNextStatement) return null
        val members = ledger.transactions.filter { it.seriesId == series.id }
        val moves = statementMoveAvailability(series, members, transaction.id, account, ledger.today, clock.now())
        val month = transaction.countingMonth
        return StatementInvoice(
            month = month,
            onStatement = isOnStatement(account, transaction),
            showYear = month.year != ledger.today.year,
            lastInstallment = entry.installmentNumber != null && entry.installmentNumber == entry.installmentCount,
            canGoBack = moves.canGoBack,
            canGoForward = moves.canGoForward,
        )
    }

    private fun isOnStatement(account: FinancialAccount?, transaction: FinancialTransaction): Boolean {
        val settleFrom = account?.settleInstallmentsFrom?.yearMonth ?: return transaction.onNextStatement
        return (transaction.onNextStatement || transaction.autoSettle) && transaction.countingMonth >= settleFrom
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
