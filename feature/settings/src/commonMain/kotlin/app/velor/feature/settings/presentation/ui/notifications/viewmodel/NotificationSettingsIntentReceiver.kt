package app.velor.feature.settings.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertType
import app.velor.core.ui.interfaces.IntentReceiver

internal interface NotificationSettingsIntentReceiver : IntentReceiver<NotificationSettingsIntentReceiver> {
    fun setTypeEnabled(type: AlertType, enabled: Boolean)
    fun setHourSheetVisible(visible: Boolean)
    fun selectHour(hour: Int)
}
