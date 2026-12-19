package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface WelcomeUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : WelcomeUiEvent
}
