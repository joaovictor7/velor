package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface AccountDetailUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : AccountDetailUiEvent
}
