package app.velor.feature.accounts.presentation.ui.edit.viewmodel

internal sealed interface AccountEditUiEvent {
    data object Close : AccountEditUiEvent
}
