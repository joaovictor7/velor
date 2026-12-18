package app.velor.shared.presentation.ui.main.viewmodel

import app.velor.core.router.model.NavigationModel

interface MainUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : MainUiEvent
}