package app.velor.feature.insights.presentation.ui.insights.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface InsightsUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : InsightsUiEvent
}
