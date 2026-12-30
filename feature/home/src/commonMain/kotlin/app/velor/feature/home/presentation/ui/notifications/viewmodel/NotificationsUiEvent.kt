package app.velor.feature.home.presentation.ui.notifications.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface NotificationsUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : NotificationsUiEvent
}
