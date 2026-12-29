package app.velor.feature.insights.presentation.ui.tag.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface TagReportUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : TagReportUiEvent
}
