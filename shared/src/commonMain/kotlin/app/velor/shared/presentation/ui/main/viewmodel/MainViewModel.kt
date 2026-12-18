package app.velor.shared.presentation.ui.main.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.domain.repository.RemoteConfigRepository
import app.velor.core.router.interfaces.NavGraph
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.shared.domain.usecase.GetAppThemeUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel internal constructor(
    private val getAppThemeUseCase: GetAppThemeUseCase,
    private val remoteConfigRepository: RemoteConfigRepository,
    private val navGraphs: List<NavGraph>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<MainUiState>, UiEvent<MainUiEvent>, MainIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(MainUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<MainUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    init {
        appThemeObservable()
        initUiState()
    }

    override fun fetchRemoteConfig() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                remoteConfigRepository.fetch()
            }
        }
    }

    private fun initUiState() {
        _uiState.update { it.setInitUiState(RootNavKey, navGraphs) }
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