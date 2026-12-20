package app.velor.feature.accounts.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_message_adjusted
import app.velor.feature.accounts.resources.account_message_archived
import app.velor.feature.accounts.resources.account_message_delete_blocked
import app.velor.feature.accounts.resources.account_message_deleted
import app.velor.feature.accounts.resources.account_message_entry_paid
import app.velor.feature.accounts.resources.account_message_entry_pending
import app.velor.feature.accounts.resources.account_message_entry_received
import app.velor.feature.accounts.resources.account_message_failed
import app.velor.feature.accounts.resources.account_message_unarchived
import org.jetbrains.compose.resources.StringResource

internal enum class AccountMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Deleted(Res.string.account_message_deleted, ToastKind.Success),
    Archived(Res.string.account_message_archived, ToastKind.Success),
    Unarchived(Res.string.account_message_unarchived, ToastKind.Success),
    BalanceAdjusted(Res.string.account_message_adjusted, ToastKind.Success),
    EntryPaid(Res.string.account_message_entry_paid, ToastKind.Success),
    EntryReceived(Res.string.account_message_entry_received, ToastKind.Success),
    EntryPending(Res.string.account_message_entry_pending, ToastKind.Success),
    DeleteBlocked(Res.string.account_message_delete_blocked, ToastKind.Error),
    Failed(Res.string.account_message_failed, ToastKind.Error),
}
