package app.velor.feature.root.presentation.ui.root.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface RootUiEvent {
    data class NavigateToBottomFeature(val navigationModel: NavigationModel) : RootUiEvent
}
