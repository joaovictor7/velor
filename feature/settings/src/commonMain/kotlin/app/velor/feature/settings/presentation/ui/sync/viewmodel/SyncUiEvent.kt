package app.velor.feature.settings.presentation.ui.sync.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface SyncUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : SyncUiEvent
}
