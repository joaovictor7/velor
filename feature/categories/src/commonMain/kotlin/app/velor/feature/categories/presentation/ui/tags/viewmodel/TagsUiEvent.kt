package app.velor.feature.categories.presentation.ui.tags.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface TagsUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : TagsUiEvent
}
