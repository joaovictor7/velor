package app.velor.feature.accounts.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.resources.toast_action_failed
import app.velor.core.designsystem.resources.toast_marked_paid
import app.velor.core.designsystem.resources.toast_marked_paid_today
import app.velor.core.designsystem.resources.toast_marked_pending
import app.velor.core.designsystem.resources.toast_marked_received
import app.velor.core.designsystem.resources.toast_marked_received_today
import app.velor.core.designsystem.resources.toast_read_failed
import app.velor.core.designsystem.resources.toast_unreadable_records
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_message_adjusted
import app.velor.feature.accounts.resources.account_message_archived
import app.velor.feature.accounts.resources.account_message_delete_blocked
import app.velor.feature.accounts.resources.account_message_deleted
import app.velor.feature.accounts.resources.account_message_unarchived
import org.jetbrains.compose.resources.StringResource
import app.velor.core.designsystem.resources.Res as DsRes

internal enum class AccountMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Deleted(Res.string.account_message_deleted, ToastKind.Success),
    Archived(Res.string.account_message_archived, ToastKind.Success),
    Unarchived(Res.string.account_message_unarchived, ToastKind.Success),
    BalanceAdjusted(Res.string.account_message_adjusted, ToastKind.Success),
    EntryPaid(DsRes.string.toast_marked_paid, ToastKind.Success),
    EntryReceived(DsRes.string.toast_marked_received, ToastKind.Success),
    EntryPaidToday(DsRes.string.toast_marked_paid_today, ToastKind.Success),
    EntryReceivedToday(DsRes.string.toast_marked_received_today, ToastKind.Success),
    EntryPending(DsRes.string.toast_marked_pending, ToastKind.Success),
    DeleteBlocked(Res.string.account_message_delete_blocked, ToastKind.Error),
    Failed(DsRes.string.toast_action_failed, ToastKind.Error),
    UnreadableRecords(DsRes.string.toast_unreadable_records, ToastKind.Error),
    ReadFailed(DsRes.string.toast_read_failed, ToastKind.Error),
}
