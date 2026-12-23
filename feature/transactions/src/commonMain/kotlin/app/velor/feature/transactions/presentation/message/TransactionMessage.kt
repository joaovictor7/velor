package app.velor.feature.transactions.presentation.message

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
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_message_deleted
import app.velor.feature.transactions.resources.tx_message_installments_saved
import app.velor.feature.transactions.resources.tx_message_monthly_saved
import app.velor.feature.transactions.resources.tx_message_yearly_saved
import app.velor.feature.transactions.resources.tx_message_off_statement
import app.velor.feature.transactions.resources.tx_message_saved
import app.velor.feature.transactions.resources.tx_message_series_deleted
import app.velor.feature.transactions.resources.tx_message_series_saved
import app.velor.feature.transactions.resources.tx_message_series_stopped
import app.velor.feature.transactions.resources.tx_message_statement_blocked
import app.velor.feature.transactions.resources.tx_message_statement_moved
import app.velor.feature.transactions.resources.tx_message_statement_off
import org.jetbrains.compose.resources.StringResource
import app.velor.core.designsystem.resources.Res as DsRes

internal sealed class TransactionMessage(
    override val text: StringResource,
    override val kind: ToastKind,
    override val args: List<Any> = emptyList(),
) : ToastMessage {
    data object Saved : TransactionMessage(Res.string.tx_message_saved, ToastKind.Success)
    data object InstallmentsSaved : TransactionMessage(Res.string.tx_message_installments_saved, ToastKind.Success)
    data object MonthlySaved : TransactionMessage(Res.string.tx_message_monthly_saved, ToastKind.Success)
    data object YearlySaved : TransactionMessage(Res.string.tx_message_yearly_saved, ToastKind.Success)
    data object MarkedPaid : TransactionMessage(DsRes.string.toast_marked_paid, ToastKind.Success)
    data object MarkedReceived : TransactionMessage(DsRes.string.toast_marked_received, ToastKind.Success)
    data object MarkedPaidToday : TransactionMessage(DsRes.string.toast_marked_paid_today, ToastKind.Success)
    data object MarkedReceivedToday : TransactionMessage(DsRes.string.toast_marked_received_today, ToastKind.Success)
    data object MarkedPending : TransactionMessage(DsRes.string.toast_marked_pending, ToastKind.Success)
    data object TakenOffStatement : TransactionMessage(Res.string.tx_message_off_statement, ToastKind.Success)
    data object Deleted : TransactionMessage(Res.string.tx_message_deleted, ToastKind.Success)
    data object SeriesSaved : TransactionMessage(Res.string.tx_message_series_saved, ToastKind.Success)
    data object SeriesDeleted : TransactionMessage(Res.string.tx_message_series_deleted, ToastKind.Success)
    data object SeriesStopped : TransactionMessage(Res.string.tx_message_series_stopped, ToastKind.Success)
    data object StatementMoveBlocked : TransactionMessage(Res.string.tx_message_statement_blocked, ToastKind.Error)
    data object StatementOff : TransactionMessage(Res.string.tx_message_statement_off, ToastKind.Error)
    data object Failed : TransactionMessage(DsRes.string.toast_action_failed, ToastKind.Error)
    data object UnreadableRecords :
        TransactionMessage(DsRes.string.toast_unreadable_records, ToastKind.Error)
    data object ReadFailed : TransactionMessage(DsRes.string.toast_read_failed, ToastKind.Error)

    data class StatementMoved(private val monthName: String) :
        TransactionMessage(Res.string.tx_message_statement_moved, ToastKind.Success, listOf(monthName))
}
