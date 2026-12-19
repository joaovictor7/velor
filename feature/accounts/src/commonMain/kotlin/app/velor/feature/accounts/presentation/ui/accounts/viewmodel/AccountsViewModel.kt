package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.byIspb
import app.velor.core.domain.finance.repository.InstitutionRepository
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
import kotlinx.coroutines.flow.map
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

    private val institutions = MutableStateFlow<Map<String, Institution>>(emptyMap())

    private var observeJob: Job? = null

    init {
        observeInstitutions()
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

    override fun openAccount(accountId: String) {
        _uiEvent.emitEvent(AccountsUiEvent.NavigateTo(NavigationModel(AccountDetailNavKey(accountId))))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(observeLedger(), institutions) { ledger, byIspb ->
                    AccountsUiState().setAccounts(ledger, byIspb)
                }.flowOn(computation),
                onError = { _uiState.update { it.setError() } },
            ) { state -> _uiState.value = state }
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
}
