package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface AccountsUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : AccountsUiEvent
}
