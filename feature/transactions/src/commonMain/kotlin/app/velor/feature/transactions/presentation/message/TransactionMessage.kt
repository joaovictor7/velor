package app.velor.feature.transactions.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.tx_message_saved
import org.jetbrains.compose.resources.StringResource

internal enum class TransactionMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Saved(Res.string.tx_message_saved, ToastKind.Success),
}
