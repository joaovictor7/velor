package app.velor.feature.home.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.home.resources.Res
import app.velor.feature.home.resources.home_message_failed
import app.velor.feature.home.resources.home_message_paid
import app.velor.feature.home.resources.home_message_pending
import app.velor.feature.home.resources.home_message_received
import org.jetbrains.compose.resources.StringResource

internal enum class HomeMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Paid(Res.string.home_message_paid, ToastKind.Success),
    Received(Res.string.home_message_received, ToastKind.Success),
    Pending(Res.string.home_message_pending, ToastKind.Success),
    Failed(Res.string.home_message_failed, ToastKind.Error),
}
