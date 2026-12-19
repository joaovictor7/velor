package app.velor.feature.login.presentation.ui.unavailable.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.UnavailableScreenAnalytic
import app.velor.feature.login.navigation.toNavKey
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class UnavailableViewModel(
    analyticSender: AnalyticSender,
    private val resolveStartDestinationUseCase: ResolveStartDestinationUseCase,
    bffEndpointRepository: BffEndpointRepository,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, UnavailableScreenAnalytic, asyncTaskUtils),
    UiState<UnavailableUiState>, UiEvent<UnavailableUiEvent>, UnavailableIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        UnavailableUiState(showDevServer = bffEndpointRepository.isOverrideAllowed)
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<UnavailableUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    override fun retry() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.setLoading(true).setRetryFailed(false) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.setRetryFailed(true) } },
                onCompletion = { _uiState.update { it.setLoading(false) } },
            ) {
                val destination = resolveStartDestinationUseCase()
                if (destination == StartDestination.UNAVAILABLE) {
                    _uiState.update { it.setRetryFailed(true) }
                } else {
                    _uiEvent.emit(
                        UnavailableUiEvent.NavigateTo(
                            NavigationModel(destination.toNavKey(), NavigationMode.REMOVE_ALL_SCREENS_STACK)
                        )
                    )
                }
            }
        }
    }

    override fun openDevServer() {
        if (!_uiState.value.showDevServer) return
        _uiEvent.emitEvent(UnavailableUiEvent.NavigateTo(NavigationModel(DevServerNavKey)))
    }
}
