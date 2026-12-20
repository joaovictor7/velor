package app.velor.core.designsystem.component.toast

import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.toast_undo
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

interface ToastMessage {
    val text: StringResource
    val kind: ToastKind
    val args: List<Any> get() = emptyList()
}

class ToastCenterMessenger<M : ToastMessage>(private val toastCenter: ToastCenter) : Messenger<M> {
    override suspend fun show(message: M, undo: (suspend () -> Unit)?) {
        toastCenter.show(
            message = getString(message.text, *message.args.toTypedArray()),
            kind = message.kind,
            actionLabel = undo?.let { getString(Res.string.toast_undo) },
            onAction = undo,
        )
    }
}
