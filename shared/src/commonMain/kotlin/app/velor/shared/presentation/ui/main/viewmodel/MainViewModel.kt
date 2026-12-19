package app.velor.shared.presentation.ui.main.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.RemoteConfigRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.CheckEmailNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.navigation.toNavKey
import app.velor.shared.domain.usecase.GetAppThemeUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel internal constructor(
    private val getAppThemeUseCase: GetAppThemeUseCase,
    private val appPreferencesRepository: AppPreferencesRepository,
    private val remoteConfigRepository: RemoteConfigRepository,
    private val resolveStartDestinationUseCase: ResolveStartDestinationUseCase,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val toastCenter: ToastCenter,
    private val financeClock: FinanceClock,
    navGraphs: List<NavGraph>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<MainUiState>, UiEvent<MainUiEvent>, MainIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(MainUiState(navGraphs = navGraphs))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<MainUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        appThemeObservable()
        hideValuesObservable()
        sessionObservable()
        startNavigation()
    }

    override fun fetchRemoteConfig() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                remoteConfigRepository.fetch()
            }
        }
    }

    override fun resumed() {
        financeClock.recheckToday()
    }

    private fun startNavigation() {
        viewModelScope.launch {
            var currentNavKey: NavKey = WelcomeNavKey
            asyncTaskUtils.runAsyncTask(
                onError = { currentNavKey = observeAuthState().first() },
            ) {
                currentNavKey = resolveStartDestinationUseCase().toNavKey()
            }
            _uiState.update { it.setFirstNavKey(currentNavKey) }
            navigateWhenCollected(currentNavKey)
            asyncTaskUtils.runFlowTask(
                flow = observeAuthState()
            ) { navKey ->
                if (navKey != currentNavKey) {
                    currentNavKey = navKey
                    navigateWhenCollected(navKey)
                }
            }
        }
    }

    private fun observeAuthState() = observeAuthStateUseCase()
        .filter { it !is AuthState.Loading }
        .map<AuthState, NavKey> { state ->
            when {
                state !is AuthState.SignedIn -> WelcomeNavKey
                state.user.requiresEmailVerification -> CheckEmailNavKey
                else -> RootNavKey
            }
        }
        .distinctUntilChanged()

    private fun navigateWhenCollected(navKey: NavKey) {
        viewModelScope.launch {
            _uiEvent.subscriptionCount.first { it > 0 }
            _uiEvent.emit(
                MainUiEvent.NavigateTo(NavigationModel(navKey, NavigationMode.REMOVE_ALL_SCREENS_STACK))
            )
        }
    }

    private fun sessionObservable() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = observeAuthStateUseCase()
                    .filter { it !is AuthState.Loading }
                    .map { state -> (state as? AuthState.SignedIn)?.user?.userId }
                    .distinctUntilChanged()
            ) { userId ->
                toastCenter.bindSession(userId)
            }
        }
    }

    private fun hideValuesObservable() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = appPreferencesRepository.hideValues
            ) { hidden ->
                _uiState.update { it.setHideValues(hidden) }
            }
        }
    }

    private fun appThemeObservable() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = getAppThemeUseCase()
            ) { appTheme ->
                _uiState.update { it.setAppTheme(appTheme) }
            }
        }
    }
}
