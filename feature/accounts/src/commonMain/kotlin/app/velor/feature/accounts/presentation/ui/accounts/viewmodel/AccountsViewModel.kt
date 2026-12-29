package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.observeByIspb
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountsScreenAnalytic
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

internal class AccountsViewModel(
    private val analyticSender: AnalyticSender,
    private val observeLedger: ObserveLedgerUseCase,
    private val institutionRepository: InstitutionRepository,
    private val computation: CoroutineDispatcher,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<AccountsUiState>, UiEvent<AccountsUiEvent>, AccountsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(AccountsUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<AccountsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(AccountsScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun newAccount() {
        _uiEvent.emitEvent(AccountsUiEvent.NavigateTo(NavigationModel(AccountEditNavKey())))
    }

    override fun setArchivedExpanded(expanded: Boolean) {
        _uiState.update { it.setArchivedExpanded(expanded) }
    }

    override fun openAccount(accountId: String) {
        _uiState.update { it.pinArchivedExpanded(accountId) }
        _uiEvent.emitEvent(AccountsUiEvent.NavigateTo(NavigationModel(AccountDetailNavKey(accountId))))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(
                    observeLedger.observeUnlessSyncing(),
                    institutionRepository.observeByIspb(),
                ) { ledger, byIspb ->
                    ledger?.let { AccountsUiState().setAccounts(it, byIspb) }
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state ->
                _uiState.update {
                    state?.copy(archivedExpandedChoice = it.archivedExpandedChoice) ?: it.setLoading()
                }
            }
        }
    }
}
