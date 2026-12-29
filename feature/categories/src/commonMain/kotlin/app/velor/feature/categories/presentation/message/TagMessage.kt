package app.velor.feature.categories.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.categories.resources.Res
import app.velor.feature.categories.resources.tag_message_deleted
import app.velor.feature.categories.resources.tag_message_failed
import org.jetbrains.compose.resources.StringResource

internal enum class TagMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Deleted(Res.string.tag_message_deleted, ToastKind.Success),
    Failed(Res.string.tag_message_failed, ToastKind.Error),
}
