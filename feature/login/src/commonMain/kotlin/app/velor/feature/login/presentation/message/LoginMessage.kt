package app.velor.feature.login.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_toast_enter_email
import app.velor.feature.login.resources.login_toast_network_error
import app.velor.feature.login.resources.login_toast_reset_sent
import app.velor.feature.login.resources.login_toast_resent
import app.velor.feature.login.resources.login_toast_too_many_requests
import app.velor.feature.login.resources.login_toast_too_many_requests_seconds
import app.velor.feature.login.resources.login_toast_unknown_error
import org.jetbrains.compose.resources.StringResource

internal sealed class LoginMessage(
    override val text: StringResource,
    override val kind: ToastKind,
    override val args: List<Any> = emptyList(),
) : ToastMessage {
    data object EnterEmail : LoginMessage(Res.string.login_toast_enter_email, ToastKind.Info)
    data class ResetSent(val email: String) :
        LoginMessage(Res.string.login_toast_reset_sent, ToastKind.Info, listOf(email))
    data class VerificationResent(val email: String) :
        LoginMessage(Res.string.login_toast_resent, ToastKind.Info, listOf(email))
    data object TooManyRequests : LoginMessage(Res.string.login_toast_too_many_requests, ToastKind.Error)
    data class TooManyRequestsWait(val seconds: Int) :
        LoginMessage(Res.string.login_toast_too_many_requests_seconds, ToastKind.Error, listOf(seconds))
    data object NetworkError : LoginMessage(Res.string.login_toast_network_error, ToastKind.Error)
    data object UnknownError : LoginMessage(Res.string.login_toast_unknown_error, ToastKind.Error)
}
