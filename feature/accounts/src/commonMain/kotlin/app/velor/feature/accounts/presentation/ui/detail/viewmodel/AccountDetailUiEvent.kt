package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.router.model.NavigationModel

internal enum class DetailMessage { Deleted, Archived, Unarchived, BalanceAdjusted, DeleteBlocked, Failed }

internal sealed interface AccountDetailUiEvent {
    data class NavigateTo(val navigationModel: NavigationModel) : AccountDetailUiEvent

    data class ShowMessage(
        val message: DetailMessage,
        val undo: (suspend () -> Unit)? = null,
    ) : AccountDetailUiEvent

    data object Close : AccountDetailUiEvent
}
