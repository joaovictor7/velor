package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class WelcomeViewModel(
    analyticSender: AnalyticSender,
    bffEndpointRepository: BffEndpointRepository,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, WelcomeScreenAnalytic, asyncTaskUtils),
    UiState<WelcomeUiState>, UiEvent<WelcomeUiEvent>, WelcomeIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        WelcomeUiState().setShowDevServer(bffEndpointRepository.isOverrideAllowed)
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<WelcomeUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    override fun openSignIn() {
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(SignInNavKey)))
    }

    override fun openSignUp() {
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(SignUpNameNavKey)))
    }

    override fun openDevServer() {
        if (!_uiState.value.showDevServer) return
        _uiEvent.emitEvent(WelcomeUiEvent.NavigateTo(NavigationModel(DevServerNavKey)))
    }
}
