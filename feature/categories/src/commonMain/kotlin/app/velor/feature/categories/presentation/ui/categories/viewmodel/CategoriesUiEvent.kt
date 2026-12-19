package app.velor.feature.categories.presentation.ui.categories.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface CategoriesUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : CategoriesUiEvent
}
