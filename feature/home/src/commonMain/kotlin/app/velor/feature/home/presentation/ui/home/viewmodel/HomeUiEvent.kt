package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel

internal sealed interface HomeUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : HomeUiEvent

    data class OpenTab(val slot: RootTabSlot) : HomeUiEvent
}
