package app.velor.feature.settings.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertType
import app.velor.core.ui.interfaces.Intent

internal sealed interface NotificationSettingsIntent : Intent<NotificationSettingsIntentReceiver> {
    data class SetTypeEnabled(private val type: AlertType, private val enabled: Boolean) : NotificationSettingsIntent {
        override fun execute(intentReceiver: NotificationSettingsIntentReceiver) =
            intentReceiver.setTypeEnabled(type, enabled)
    }

    data class SetHourSheetVisible(private val visible: Boolean) : NotificationSettingsIntent {
        override fun execute(intentReceiver: NotificationSettingsIntentReceiver) =
            intentReceiver.setHourSheetVisible(visible)
    }

    data class SelectHour(private val hour: Int) : NotificationSettingsIntent {
        override fun execute(intentReceiver: NotificationSettingsIntentReceiver) = intentReceiver.selectHour(hour)
    }
}
