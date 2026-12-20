package app.velor.feature.settings.presentation.ui.settings.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.repository.FinanceStorageAvailability
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import app.velor.feature.settings.presentation.message.SettingsMessage
import app.velor.feature.settings.presentation.model.SyncStatusUi
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow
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
    private val principalCurrency: PrincipalCurrencyRepository,
    storageAvailability: FinanceStorageAvailability,
    private val messenger: Messenger<SettingsMessage>,
    private val signOutUseCase: SignOutUseCase,
    entryProviders: List<SettingsEntryProvider>,
    private val asyncTaskUtils: AsyncTaskUtils,
    syncStatus: Flow<SyncStatusUi>? = null,
) : BaseViewModel(), UiState<SettingsUiState>, UiEvent<SettingsUiEvent>, SettingsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            versionName = buildConfigProvider.buildConfig.versionName,
            versionCode = buildConfigProvider.buildConfig.versionCode,
            showDevServer = bffEndpointRepository.isOverrideAllowed,
            principalCurrencyAvailable = storageAvailability.isAvailable(),
            entries = entryProviders.flatMap { it.entries }.sortedBy { it.order },
        )
    )
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SettingsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        observePreferences()
        observePrincipalCurrency()
        observeSync(syncStatus)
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

    override fun setCurrencySheetVisible(visible: Boolean) {
        if (visible && !_uiState.value.principalCurrencyAvailable) return
        _uiState.update { it.copy(currencySheetVisible = visible) }
    }

    override fun selectPrincipalCurrency(currency: String) {
        val state = _uiState.value
        if (!state.principalCurrencyAvailable || !SupportedCurrencies.isSupported(currency)) return
        _uiState.update { it.copy(currencySheetVisible = false) }
        if (currency == state.principalCurrency) return
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { messenger.show(SettingsMessage.PrincipalCurrencyFailed) }) {
                principalCurrency.set(currency)
            }
        }
    }

    override fun openDevServer() {
        if (!_uiState.value.showDevServer) return
        _uiEvent.emitEvent(SettingsUiEvent.NavigateTo(NavigationModel(DevServerNavKey)))
    }

    override fun openSync() {
        if (_uiState.value.sync == null) return
        _uiEvent.emitEvent(SettingsUiEvent.NavigateTo(NavigationModel(SyncNavKey)))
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

    private fun observePrincipalCurrency() {
        if (!_uiState.value.principalCurrencyAvailable) return
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = principalCurrency.observe()) { currency ->
                _uiState.update { it.copy(principalCurrency = currency) }
            }
        }
    }

    private fun observeSync(status: Flow<SyncStatusUi>?) {
        if (status == null) return
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = status) { current -> _uiState.update { it.copy(sync = current) } }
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
