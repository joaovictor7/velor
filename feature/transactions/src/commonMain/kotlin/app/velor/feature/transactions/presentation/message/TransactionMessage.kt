package app.velor.feature.transactions.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_message_deleted
import app.velor.feature.transactions.resources.tx_message_failed
import app.velor.feature.transactions.resources.tx_message_installment_moved
import app.velor.feature.transactions.resources.tx_message_installments_saved
import app.velor.feature.transactions.resources.tx_message_monthly_saved
import app.velor.feature.transactions.resources.tx_message_off_statement
import app.velor.feature.transactions.resources.tx_message_paid
import app.velor.feature.transactions.resources.tx_message_pending
import app.velor.feature.transactions.resources.tx_message_received
import app.velor.feature.transactions.resources.tx_message_saved
import app.velor.feature.transactions.resources.tx_message_series_deleted
import app.velor.feature.transactions.resources.tx_message_series_saved
import app.velor.feature.transactions.resources.tx_message_series_stopped
import app.velor.feature.transactions.resources.tx_message_statement_blocked
import app.velor.feature.transactions.resources.tx_message_statement_moved
import app.velor.feature.transactions.resources.tx_message_statement_off
import org.jetbrains.compose.resources.StringResource

internal sealed class TransactionMessage(
    override val text: StringResource,
    override val kind: ToastKind,
    override val args: List<Any> = emptyList(),
) : ToastMessage {
    data object Saved : TransactionMessage(Res.string.tx_message_saved, ToastKind.Success)
    data object InstallmentsSaved : TransactionMessage(Res.string.tx_message_installments_saved, ToastKind.Success)
    data object MonthlySaved : TransactionMessage(Res.string.tx_message_monthly_saved, ToastKind.Success)
    data object MarkedPaid : TransactionMessage(Res.string.tx_message_paid, ToastKind.Success)
    data object MarkedReceived : TransactionMessage(Res.string.tx_message_received, ToastKind.Success)
    data object MarkedPending : TransactionMessage(Res.string.tx_message_pending, ToastKind.Success)
    data object TakenOffStatement : TransactionMessage(Res.string.tx_message_off_statement, ToastKind.Success)
    data object Deleted : TransactionMessage(Res.string.tx_message_deleted, ToastKind.Success)
    data object SeriesSaved : TransactionMessage(Res.string.tx_message_series_saved, ToastKind.Success)
    data object SeriesDeleted : TransactionMessage(Res.string.tx_message_series_deleted, ToastKind.Success)
    data object SeriesStopped : TransactionMessage(Res.string.tx_message_series_stopped, ToastKind.Success)
    data object StatementMoveBlocked : TransactionMessage(Res.string.tx_message_statement_blocked, ToastKind.Error)
    data object StatementOff : TransactionMessage(Res.string.tx_message_statement_off, ToastKind.Error)
    data object Failed : TransactionMessage(Res.string.tx_message_failed, ToastKind.Error)

    data class StatementMoved(val monthName: String) :
        TransactionMessage(Res.string.tx_message_statement_moved, ToastKind.Success, listOf(monthName))

    data class InstallmentMoved(val monthName: String) :
        TransactionMessage(Res.string.tx_message_installment_moved, ToastKind.Success, listOf(monthName))
}
