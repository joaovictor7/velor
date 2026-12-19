package app.velor.feature.profile.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.profile.resources.Res
import app.velor.feature.profile.resources.profile_message_email_requested
import app.velor.feature.profile.resources.profile_message_name_changed
import app.velor.feature.profile.resources.profile_message_password_changed
import app.velor.feature.profile.resources.profile_message_reset_sent
import org.jetbrains.compose.resources.StringResource

internal enum class ProfileMessage(override val text: StringResource, override val kind: ToastKind) : ToastMessage {
    NameChanged(Res.string.profile_message_name_changed, ToastKind.Success),
    EmailRequested(Res.string.profile_message_email_requested, ToastKind.Info),
    PasswordChanged(Res.string.profile_message_password_changed, ToastKind.Success),
    ResetSent(Res.string.profile_message_reset_sent, ToastKind.Info),
}
