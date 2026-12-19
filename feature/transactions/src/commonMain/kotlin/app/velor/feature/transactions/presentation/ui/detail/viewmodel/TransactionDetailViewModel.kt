package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.ledger.LedgerEntryFactory
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.model.FinanceError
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class TransactionDetailViewModel(
    private val transactionId: String,
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val categories: CategoryRepository,
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val setSettled: SetTransactionSettledUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val messenger: Messenger<TransactionMessage>,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TransactionDetailUiState>, UiEvent<TransactionDetailUiEvent>,
    TransactionDetailIntentReceiver {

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

    override fun edit() {
        val entry = _uiState.value.entry?.takeIf { it.simple } ?: return
        navigate(TransactionEditNavKey(transactionId = entry.id, entryId = ids.newId()))
    }

    override fun duplicate() {
        val entry = _uiState.value.entry?.takeIf { it.simple } ?: return
        navigate(TransactionEditNavKey(duplicateOfId = entry.id, entryId = ids.newId()))
    }

    override fun togglePaid() {
        val state = _uiState.value
        val entry = state.entry ?: return
        if (state.busy) return
        val onInvoice = entry.status == LedgerEntryStatus.OnInvoice
        val settle = entry.status != LedgerEntryStatus.Settled && !onInvoice
        if (settle && !entry.canPay) return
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
                        _uiState.update { it.copy(closed = true) }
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
        if (state.busy || !(entry.simple || entry.kind == LedgerEntryKind.Adjustment)) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TransactionMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                transactions.delete(transactionId, clock.now())
                messenger.show(TransactionMessage.Deleted, undo = { transactions.restore(transactionId, clock.now()) })
                _uiState.update { it.copy(closed = true) }
            }
        }
    }

    private fun navigate(navKey: NavKey) {
        _uiEvent.emitEvent(TransactionDetailUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger(),
                    categories.observeAll(),
                    series.observeAll(),
                ) { ledger, cats, seriesList ->
                    val transaction = ledger.transactions.firstOrNull { it.id == transactionId }
                    transaction?.let { LedgerEntryFactory(ledger, cats, seriesList).create(it) }
                }.flowOn(computation),
                onError = { _uiState.update { it.copy(status = DetailStatus.Error) } },
            ) { entry ->
                _uiState.update {
                    if (entry == null) {
                        if (it.busy) it else it.copy(status = DetailStatus.NotFound, entry = null)
                    } else {
                        it.copy(status = DetailStatus.Ready, entry = entry)
                    }
                }
            }
        }
    }
}
