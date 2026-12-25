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
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.feature.settings.presentation.model.SignOutBlock
import app.velor.feature.settings.presentation.model.SignOutError
import app.velor.feature.settings.presentation.model.SignOutPrompt
import app.velor.feature.settings.presentation.model.SignOutSyncResult
import app.velor.feature.settings.presentation.model.SyncStatusUi
import app.velor.feature.settings.presentation.model.toSignOutResult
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
    private val runSync: (suspend () -> SyncOutcome)? = null,
    private val isOnline: () -> Boolean = { true },
    dataOnDevice: Boolean = true,
) : BaseViewModel(), UiState<SettingsUiState>, UiEvent<SettingsUiEvent>, SettingsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            versionName = buildConfigProvider.buildConfig.versionName,
            versionCode = buildConfigProvider.buildConfig.versionCode,
            showDevServer = bffEndpointRepository.isOverrideAllowed,
            principalCurrencyAvailable = storageAvailability.isAvailable(),
            entries = entryProviders.flatMap { it.entries }.sortedBy { it.order },
            dataOnDevice = dataOnDevice,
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
        val sync = _uiState.value.sync
        val refused = if (_uiState.value.dataOnDevice) 0 else sync?.unsendable ?: 0
        val prompt = if (runSync != null && sync != null && sync.sendable + refused > 0) {
            val refusedOnly = sync.sendable == 0
            SignOutPrompt(
                pending = sync.sendable + refused,
                block = if (refusedOnly) null else blockOf(sync.phase),
                refusedOnly = refusedOnly,
            )
        } else {
            null
        }
        _uiState.update { it.copy(signOutConfirmVisible = prompt == null, signOutPrompt = prompt) }
    }

    override fun dismissSignOut() {
        if (_uiState.value.signOutPrompt?.syncing == true) return
        _uiState.update { it.setSignOutConfirmVisible(false).copy(signOutPrompt = null) }
    }

    override fun confirmSignOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.setSignOutConfirmVisible(false) }
        signOut()
    }

    override fun signOutAnyway() {
        val prompt = _uiState.value.signOutPrompt ?: return
        if (prompt.syncing || _uiState.value.isSigningOut) return
        _uiState.update { it.copy(signOutPrompt = null) }
        signOut()
    }

    override fun syncAndSignOut() {
        val sync = runSync ?: return
        val prompt = _uiState.value.signOutPrompt ?: return
        if (prompt.syncing || prompt.block != null || prompt.refusedOnly) return
        _uiState.update { it.copy(signOutPrompt = prompt.copy(syncing = true, error = null)) }
        viewModelScope.launch {
            val failed = { updatePrompt { it.copy(syncing = false, error = SignOutError.Server) } }
            asyncTaskUtils.runAsyncTask(onError = { failed() }) {
                when (val result = sync().toSignOutResult()) {
                    SignOutSyncResult.Done -> {
                        _uiState.update { it.copy(signOutPrompt = null) }
                        signOut()
                    }
                    is SignOutSyncResult.Blocked -> updatePrompt { it.copy(syncing = false, block = result.block) }
                    is SignOutSyncResult.Failed -> updatePrompt { it.copy(syncing = false, error = result.error) }
                }
            }
        }
    }

    private fun blockOf(phase: SyncPhase) = when {
        phase == SyncPhase.EmailNotVerified -> SignOutBlock.EmailNotVerified
        phase == SyncPhase.Offline || !isOnline() -> SignOutBlock.Offline
        else -> null
    }

    private fun updatePrompt(change: (SignOutPrompt) -> SignOutPrompt) {
        _uiState.update { state -> state.copy(signOutPrompt = state.signOutPrompt?.let(change)) }
    }

    private fun signOut() {
        if (_uiState.value.isSigningOut) return
        _uiState.update { it.setSigningOut(true) }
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
