package app.velor.feature.settings.presentation.ui.notifications.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.NotificationSettingsScreenAnalytic
import app.velor.feature.settings.presentation.message.SettingsMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class NotificationSettingsViewModel(
    private val analyticSender: AnalyticSender,
    private val alertPreferences: AlertPreferencesRepository,
    private val messenger: Messenger<SettingsMessage>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<NotificationSettingsUiState>, NotificationSettingsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(NotificationSettingsUiState())
    override val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            asyncTaskUtils.runFlowTask(flow = alertPreferences.preferences) { preferences ->
                _uiState.update { it.copy(preferences = preferences) }
            }
        }
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(NotificationSettingsScreenAnalytic))
            }
        }
    }

    override fun setTypeEnabled(type: AlertType, enabled: Boolean) {
        save { alertPreferences.setEnabled(type, enabled) }
    }

    override fun setHourSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(hourSheetVisible = visible && it.anyTypeEnabled) }
    }

    override fun selectHour(hour: Int) {
        val current = _uiState.value.preferences?.hour
        _uiState.update { it.copy(hourSheetVisible = false) }
        if (hour == current) return
        save { alertPreferences.setHour(hour) }
    }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { messenger.show(SettingsMessage.NotificationsFailed) }) {
                write()
            }
        }
    }
}
