package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.router.model.NavigationModel

internal sealed interface LedgerUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : LedgerUiEvent
}
