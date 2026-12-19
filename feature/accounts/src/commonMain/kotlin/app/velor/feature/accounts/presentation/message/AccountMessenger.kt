package app.velor.feature.accounts.presentation.message

import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_message_adjusted
import app.velor.feature.accounts.resources.account_message_archived
import app.velor.feature.accounts.resources.account_message_delete_blocked
import app.velor.feature.accounts.resources.account_message_deleted
import app.velor.feature.accounts.resources.account_message_failed
import app.velor.feature.accounts.resources.account_message_undo
import app.velor.feature.accounts.resources.account_message_unarchived
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

internal enum class AccountMessage(val text: StringResource, val kind: ToastKind) {
    Deleted(Res.string.account_message_deleted, ToastKind.Success),
    Archived(Res.string.account_message_archived, ToastKind.Success),
    Unarchived(Res.string.account_message_unarchived, ToastKind.Success),
    BalanceAdjusted(Res.string.account_message_adjusted, ToastKind.Success),
    DeleteBlocked(Res.string.account_message_delete_blocked, ToastKind.Error),
    Failed(Res.string.account_message_failed, ToastKind.Error),
}

internal interface AccountMessenger {
    suspend fun show(message: AccountMessage, undo: (suspend () -> Unit)? = null)
}

internal class ToastAccountMessenger(private val toastCenter: ToastCenter) : AccountMessenger {
    override suspend fun show(message: AccountMessage, undo: (suspend () -> Unit)?) {
        toastCenter.show(
            message = getString(message.text),
            kind = message.kind,
            actionLabel = undo?.let { getString(Res.string.account_message_undo) },
            onAction = undo,
        )
    }
}
