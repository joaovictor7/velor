package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface TransactionEditUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : TransactionEditUiEvent
}
