package app.velor.feature.settings.presentation.ui.settings.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SettingsViewModel(
    private val analyticSender: AnalyticSender,
    private val appPreferencesRepository: AppPreferencesRepository,
    buildConfigProvider: BuildConfigProvider,
    bffEndpointRepository: BffEndpointRepository,
    private val signOutUseCase: SignOutUseCase,
    entryProviders: List<SettingsEntryProvider>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<SettingsUiState>, UiEvent<SettingsUiEvent>, SettingsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            versionName = buildConfigProvider.buildConfig.versionName,
            versionCode = buildConfigProvider.buildConfig.versionCode,
            showDevServer = bffEndpointRepository.isOverrideAllowed,
            entries = entryProviders.flatMap { it.entries }.sortedBy { it.order },
        )
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SettingsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        observePreferences()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(SettingsScreenAnalytic))
            }
        }
    }

    override fun setTheme(theme: Theme) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { appPreferencesRepository.setTheme(theme) }
        }
    }

    override fun setHideValues(hidden: Boolean) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask { appPreferencesRepository.setHideValues(hidden) }
        }
    }

    override fun openDevServer() {
        if (!_uiState.value.showDevServer) return
        _uiEvent.emitEvent(SettingsUiEvent.NavigateTo(NavigationModel(DevServerNavKey)))
    }

    override fun openEntry(navKey: NavKey) {
        if (_uiState.value.entries.none { it.navKey == navKey }) return
        _uiEvent.emitEvent(SettingsUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    override fun requestSignOut() {
        _uiState.update { it.setSignOutConfirmVisible(true) }
    }

    override fun dismissSignOut() {
        _uiState.update { it.setSignOutConfirmVisible(false) }
    }

    override fun confirmSignOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.setSignOutConfirmVisible(false).setSigningOut(true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onCompletion = { _uiState.update { it.setSigningOut(false) } },
            ) { signOutUseCase() }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(appPreferencesRepository.theme, appPreferencesRepository.hideValues, ::Pair)
            ) { (theme, hideValues) ->
                _uiState.update { it.setPreferences(theme, hideValues) }
            }
        }
    }
}
