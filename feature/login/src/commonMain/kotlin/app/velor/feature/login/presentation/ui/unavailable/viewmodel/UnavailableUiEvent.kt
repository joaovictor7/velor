package app.velor.feature.login.presentation.ui.unavailable.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface UnavailableUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : UnavailableUiEvent
}
