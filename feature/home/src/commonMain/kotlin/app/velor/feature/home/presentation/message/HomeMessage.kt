package app.velor.feature.home.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toast_action_failed
import app.velor.core.designsystem.resources.toast_marked_paid
import app.velor.core.designsystem.resources.toast_marked_paid_today
import app.velor.core.designsystem.resources.toast_marked_pending
import app.velor.core.designsystem.resources.toast_marked_received
import app.velor.core.designsystem.resources.toast_marked_received_today
import org.jetbrains.compose.resources.StringResource

internal enum class HomeMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Paid(Res.string.toast_marked_paid, ToastKind.Success),
    Received(Res.string.toast_marked_received, ToastKind.Success),
    PaidToday(Res.string.toast_marked_paid_today, ToastKind.Success),
    ReceivedToday(Res.string.toast_marked_received_today, ToastKind.Success),
    Pending(Res.string.toast_marked_pending, ToastKind.Success),
    Failed(Res.string.toast_action_failed, ToastKind.Error),
}
