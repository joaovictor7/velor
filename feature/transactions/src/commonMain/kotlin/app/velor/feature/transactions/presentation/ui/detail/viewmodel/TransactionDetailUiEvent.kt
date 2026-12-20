package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface TransactionDetailUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : TransactionDetailUiEvent
}
