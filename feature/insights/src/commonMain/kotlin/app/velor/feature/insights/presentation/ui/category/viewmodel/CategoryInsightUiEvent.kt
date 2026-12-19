package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface CategoryInsightUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : CategoryInsightUiEvent
}
