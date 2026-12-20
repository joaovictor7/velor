package app.velor.feature.categories.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.categories.resources.Res
import app.velor.feature.categories.resources.category_message_delete_blocked
import app.velor.feature.categories.resources.category_message_deleted
import app.velor.feature.categories.resources.category_message_failed
import org.jetbrains.compose.resources.StringResource

internal enum class CategoryMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    Deleted(Res.string.category_message_deleted, ToastKind.Success),
    DeleteBlocked(Res.string.category_message_delete_blocked, ToastKind.Error),
    Failed(Res.string.category_message_failed, ToastKind.Error),
}
