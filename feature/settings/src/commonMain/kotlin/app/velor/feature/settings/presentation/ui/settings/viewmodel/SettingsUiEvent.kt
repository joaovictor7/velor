package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface SettingsUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : SettingsUiEvent
}
