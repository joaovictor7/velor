package app.velor.feature.settings.presentation.ui.notifications.viewmodel

import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType

internal data class NotificationSettingsUiState(
    val preferences: AlertPreferences? = null,
    val hourSheetVisible: Boolean = false,
) {
    val anyTypeEnabled get() = preferences != null && AlertType.entries.any(preferences::isEnabled)
}
