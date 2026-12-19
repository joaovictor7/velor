package app.velor.feature.transactions.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_message_deleted
import app.velor.feature.transactions.resources.tx_message_failed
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
import org.jetbrains.compose.resources.StringResource

internal enum class TransactionMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Saved(Res.string.tx_message_saved, ToastKind.Success),
    InstallmentsSaved(Res.string.tx_message_installments_saved, ToastKind.Success),
    MonthlySaved(Res.string.tx_message_monthly_saved, ToastKind.Success),
    MarkedPaid(Res.string.tx_message_paid, ToastKind.Success),
    MarkedReceived(Res.string.tx_message_received, ToastKind.Success),
    MarkedPending(Res.string.tx_message_pending, ToastKind.Success),
    TakenOffStatement(Res.string.tx_message_off_statement, ToastKind.Success),
    Deleted(Res.string.tx_message_deleted, ToastKind.Success),
    SeriesSaved(Res.string.tx_message_series_saved, ToastKind.Success),
    SeriesDeleted(Res.string.tx_message_series_deleted, ToastKind.Success),
    SeriesStopped(Res.string.tx_message_series_stopped, ToastKind.Success),
    Failed(Res.string.tx_message_failed, ToastKind.Error),
}
