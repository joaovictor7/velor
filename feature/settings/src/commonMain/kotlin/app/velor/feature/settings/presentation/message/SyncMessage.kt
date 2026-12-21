package app.velor.feature.settings.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.sync_done
import app.velor.feature.settings.resources.sync_offline_toast
import org.jetbrains.compose.resources.StringResource

internal enum class SyncMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Done(Res.string.sync_done, ToastKind.Success),
    Offline(Res.string.sync_offline_toast, ToastKind.Info),
}
