package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.differenceTo
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.designsystem.util.signedAmount
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountDetailScreenAnalytic
import app.velor.feature.accounts.presentation.mapper.byIspb
import app.velor.feature.accounts.presentation.mapper.toItem
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.yearMonth

internal class AccountDetailViewModel(
    private val accountId: String,
    private val analyticSender: AnalyticSender,
    observeLedger: ObserveLedgerUseCase,
    institutionRepository: InstitutionRepository,
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val deleteAccount: DeleteAccountUseCase,
    private val adjustAccountBalance: AdjustAccountBalanceUseCase,
    private val clock: FinanceClock,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountDetailUiState>, UiEvent<AccountDetailUiEvent>, AccountDetailIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountDetailUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<AccountDetailUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var ledger: Ledger? = null
    private var institutions: Map<String, Institution> = emptyMap()
    private var adjustDraft: AdjustDraft? = null

    private data class AdjustDraft(val magnitudeCents: Long, val negative: Boolean, val saving: Boolean = false)

    init {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(observeLedger(), institutionRepository.observeCatalog(), ::Pair),
                onError = { _uiState.update { it.setError() } },
            ) { (latest, catalog) ->
                ledger = latest
                institutions = catalog.byIspb()
                refresh()
            }
        }
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(AccountDetailScreenAnalytic))
            }
        }
    }

    override fun edit() {
        _uiEvent.emitEvent(AccountDetailUiEvent.NavigateTo(NavigationModel(AccountEditNavKey(accountId))))
    }

    override fun openAdjust() {
        val current = ledger?.balance(accountId) ?: return
        adjustDraft = AdjustDraft(magnitudeCents = abs(current), negative = current < 0)
        refresh()
    }

    override fun dismissAdjust() {
        adjustDraft = null
        refresh()
    }

    override fun setAdjustAmount(magnitudeCents: Long, negative: Boolean) {
        val draft = adjustDraft ?: return
        adjustDraft = draft.copy(magnitudeCents = magnitudeCents, negative = negative)
        refresh()
    }

    override fun confirmAdjust() {
        val draft = adjustDraft ?: return
        val state = _uiState.value.adjust ?: return
        if (draft.saving || state.differenceCents == 0L) return
        adjustDraft = draft.copy(saving = true)
        refresh()
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = {
                    adjustDraft = adjustDraft?.copy(saving = false)
                    refresh()
                    _uiEvent.emit(AccountDetailUiEvent.ShowMessage(DetailMessage.Failed))
                },
            ) {
                val real = signedAmount(draft.magnitudeCents, draft.negative)
                when (val result = adjustAccountBalance(accountId, real)) {
                    is FinanceResult.Success -> {
                        adjustDraft = null
                        refresh()
                        val adjustmentId = result.value.id
                        _uiEvent.emit(
                            AccountDetailUiEvent.ShowMessage(
                                DetailMessage.BalanceAdjusted,
                                undo = { transactions.delete(adjustmentId, clock.now()) },
                            ),
                        )
                    }
                    is FinanceResult.Failure -> {
                        adjustDraft = if (result.error == FinanceError.NoBalanceDifference) null else adjustDraft
                        adjustDraft = adjustDraft?.copy(saving = false)
                        refresh()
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
                onError = { _uiEvent.emit(AccountDetailUiEvent.ShowMessage(DetailMessage.Failed)) },
                onCompletion = { _uiState.update { it.setBusy(false) } },
            ) {
                val stored = accounts.get(accountId) ?: return@runAsyncTask
                val now = clock.now()
                val archive = !stored.isArchived
                accounts.upsert(stored.copy(archivedAt = if (archive) now else null, updatedAt = now))
                val message = if (archive) DetailMessage.Archived else DetailMessage.Unarchived
                _uiEvent.emit(AccountDetailUiEvent.ShowMessage(message))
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
                onError = { _uiEvent.emit(AccountDetailUiEvent.ShowMessage(DetailMessage.Failed)) },
                onCompletion = { _uiState.update { it.setBusy(false) } },
            ) {
                if (deleteAccount(accountId)) {
                    val undo: suspend () -> Unit = { accounts.restore(accountId, clock.now()) }
                    _uiEvent.emit(AccountDetailUiEvent.ShowMessage(DetailMessage.Deleted, undo))
                    _uiEvent.emit(AccountDetailUiEvent.Close)
                } else {
                    _uiEvent.emit(AccountDetailUiEvent.ShowMessage(DetailMessage.DeleteBlocked))
                }
            }
        }
    }

    private fun refresh() {
        val current = ledger ?: return
        val account = current.accounts.firstOrNull { it.id == accountId }
        _uiState.update { state ->
            if (account == null) {
                state.copy(status = DetailStatus.NotFound, account = null, adjust = null)
            } else {
                val item = account.toItem(current, institutions)
                state.copy(
                    status = DetailStatus.Ready,
                    account = item,
                    forecastDate = current.today.yearMonth.lastDay,
                    hasTransactions = current.transactions.any {
                        it.accountId == accountId || it.counterAccountId == accountId
                    },
                    adjust = adjustDraft?.let { draft ->
                        AdjustState(
                            magnitudeCents = draft.magnitudeCents,
                            negative = draft.negative,
                            currentBalanceCents = item.balanceCents,
                            differenceCents = current.differenceTo(
                                accountId,
                                signedAmount(draft.magnitudeCents, draft.negative),
                            ),
                            saving = draft.saving,
                        )
                    },
                )
            }
        }
    }
}
