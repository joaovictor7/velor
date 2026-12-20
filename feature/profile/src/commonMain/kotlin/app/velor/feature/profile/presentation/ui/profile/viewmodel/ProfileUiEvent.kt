package app.velor.feature.profile.presentation.ui.profile.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface ProfileUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : ProfileUiEvent
}
