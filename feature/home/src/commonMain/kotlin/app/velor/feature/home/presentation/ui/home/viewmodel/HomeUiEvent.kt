package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface HomeUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : HomeUiEvent
}
