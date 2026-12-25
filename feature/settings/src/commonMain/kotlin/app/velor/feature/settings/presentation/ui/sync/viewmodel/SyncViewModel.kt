package app.velor.feature.settings.presentation.ui.sync.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.profile.ProfileNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SyncScreenAnalytic
import app.velor.feature.settings.presentation.message.SyncMessage
import app.velor.feature.settings.presentation.model.SyncStatusUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class SyncViewModel(
    private val analyticSender: AnalyticSender,
    private val runSync: suspend () -> SyncOutcome,
    status: Flow<SyncStatusUi>,
    private val messenger: Messenger<SyncMessage>,
    private val asyncTaskUtils: AsyncTaskUtils,
    dataOnDevice: Boolean = true,
) : BaseViewModel(), UiState<SyncUiState>, UiEvent<SyncUiEvent>, SyncIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(SyncUiState(dataOnDevice = dataOnDevice))
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SyncUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var requesting = false

    init {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = status) { current -> _uiState.update { it.copy(status = current) } }
        }
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(SyncScreenAnalytic))
            }
        }
    }

    override fun syncNow() {
        val phase = _uiState.value.status?.phase ?: return
        if (phase == SyncPhase.EmailNotVerified) {
            _uiEvent.emitEvent(SyncUiEvent.NavigateTo(NavigationModel(ProfileNavKey)))
            return
        }
        if (phase == SyncPhase.Offline) {
            viewModelScope.launch { asyncTaskUtils.runAsyncTask { messenger.show(SyncMessage.Offline) } }
            return
        }
        if (phase == SyncPhase.Running || requesting) return
        requesting = true
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onCompletion = { requesting = false }) { announce(runSync()) }
        }
    }

    private suspend fun announce(outcome: SyncOutcome) {
        when {
            outcome is SyncOutcome.Completed && outcome.rejected.isEmpty() -> messenger.show(SyncMessage.Done)
            outcome is SyncOutcome.Offline -> messenger.show(SyncMessage.Offline)
        }
    }
}
