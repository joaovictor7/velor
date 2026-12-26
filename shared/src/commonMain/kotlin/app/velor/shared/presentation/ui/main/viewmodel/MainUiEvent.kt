package app.velor.shared.presentation.ui.main.viewmodel

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.model.NavigationModel

interface MainUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : MainUiEvent

    data class Resume(val navKey: NavKey) : MainUiEvent
}