package app.velor.shared.presentation.ui.main.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.sync_data_updated
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.navigation.toNavKey
import app.velor.shared.domain.usecase.GetAppThemeUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

private const val USER_ID_KEY = "session_user_id"

class MainViewModel internal constructor(
    private val getAppThemeUseCase: GetAppThemeUseCase,
    private val appPreferencesRepository: AppPreferencesRepository,
    private val resolveStartDestinationUseCase: ResolveStartDestinationUseCase,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val toastCenter: ToastCenter,
    private val financeClock: FinanceClock,
    private val syncTrigger: SyncTrigger,
    navGraphs: List<NavGraph>,
    private val asyncTaskUtils: AsyncTaskUtils,
    private val savedState: SavedStateHandle,
    private val newSyncData: Flow<Unit>,
    private val dataUpdatedMessage: suspend () -> String = { getString(Res.string.sync_data_updated) },
) : BaseViewModel(), UiState<MainUiState>, UiEvent<MainUiEvent>, MainIntentReceiver {

    override val intentReceiver = this

    private val restoredUserId: String? = savedState[USER_ID_KEY]

    private val _uiState = MutableStateFlow(MainUiState(navGraphs = navGraphs))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<MainUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var syncScreenVisible = false

    init {
        appThemeObservable()
        hideValuesObservable()
        sessionObservable()
        newSyncDataObservable()
        startNavigation()
    }

    override fun resumed() {
        financeClock.recheckToday()
        syncTrigger.onAppResumed()
    }

    override fun syncScreenVisibilityChanged(visible: Boolean) {
        syncScreenVisible = visible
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
            emitWhenCollected(startEvent(currentNavKey))
            asyncTaskUtils.runFlowTask(
                flow = observeAuthState()
            ) { navKey ->
                if (navKey != currentNavKey) {
                    currentNavKey = navKey
                    if (navKey == RootNavKey) toastCenter.state.clear()
                    emitWhenCollected(replaceStack(navKey))
                }
            }
        }
    }

    private fun observeAuthState() = observeAuthStateUseCase()
        .filter { it !is AuthState.Loading }
        .map { state ->
            when (state) {
                is AuthState.SignedIn -> state.user.startDestination.toNavKey()
                AuthState.Unavailable -> StartDestination.UNAVAILABLE.toNavKey()
                else -> WelcomeNavKey
            }
        }
        .distinctUntilChanged()

    private suspend fun startEvent(navKey: NavKey): MainUiEvent {
        val sameSession = navKey == RootNavKey && restoredUserId != null && restoredUserId == signedInUserId()
        return if (sameSession) MainUiEvent.Resume(navKey) else replaceStack(navKey)
    }

    private suspend fun signedInUserId(): String? {
        val state = observeAuthStateUseCase().first { it !is AuthState.Loading }
        return (state as? AuthState.SignedIn)?.user?.userId
    }

    private fun replaceStack(navKey: NavKey) =
        MainUiEvent.NavigateTo(NavigationModel(navKey, NavigationMode.REMOVE_ALL_SCREENS_STACK))

    private fun emitWhenCollected(event: MainUiEvent) {
        viewModelScope.launch {
            _uiEvent.subscriptionCount.first { it > 0 }
            _uiEvent.emit(event)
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
                savedState[USER_ID_KEY] = userId
                toastCenter.bindSession(userId)
            }
        }
    }

    private fun newSyncDataObservable() {
        viewModelScope.launch {
            newSyncData
                .filterNot { syncScreenVisible }
                .collectLatest {
                    asyncTaskUtils.runAsyncTask {
                        toastCenter.showWhenEmpty(dataUpdatedMessage) { !syncScreenVisible }
                    }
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
