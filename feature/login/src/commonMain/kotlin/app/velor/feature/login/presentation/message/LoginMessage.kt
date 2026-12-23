package app.velor.feature.login.presentation.message

import app.velor.core.designsystem.component.toast.ToastMessage
import app.velor.core.designsystem.component.toast.enums.ToastKind
import app.velor.core.domain.model.auth.AuthError
import app.velor.feature.login.resources.Res
import app.velor.feature.login.resources.login_error_endpoint_not_configured
import app.velor.feature.login.resources.login_error_service_unavailable
import app.velor.feature.login.resources.login_toast_consent_outdated
import app.velor.feature.login.resources.login_toast_enter_email
import app.velor.feature.login.resources.login_toast_google_account_exists
import app.velor.feature.login.resources.login_toast_google_failed
import app.velor.feature.login.resources.login_toast_google_no_account
import app.velor.feature.login.resources.login_toast_google_unavailable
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
    data class TooManyRequestsWait(private val seconds: Int) :
        LoginMessage(Res.string.login_toast_too_many_requests_seconds, ToastKind.Error, listOf(seconds))
    data object NetworkError : LoginMessage(Res.string.login_toast_network_error, ToastKind.Error)
    data object GoogleNoAccount : LoginMessage(Res.string.login_toast_google_no_account, ToastKind.Error)
    data object GoogleUnavailable : LoginMessage(Res.string.login_toast_google_unavailable, ToastKind.Error)
    data object GoogleAccountExists : LoginMessage(Res.string.login_toast_google_account_exists, ToastKind.Error)
    data object ConsentOutdated : LoginMessage(Res.string.login_toast_consent_outdated, ToastKind.Info)
    data object GoogleFailed : LoginMessage(Res.string.login_toast_google_failed, ToastKind.Error)
    data object ServiceUnavailable :
        LoginMessage(Res.string.login_error_service_unavailable, ToastKind.Error)
    data object EndpointNotConfigured :
        LoginMessage(Res.string.login_error_endpoint_not_configured, ToastKind.Error)
    data object UnknownError : LoginMessage(Res.string.login_toast_unknown_error, ToastKind.Error)
}

internal fun Throwable.toCommonMessage(): LoginMessage? = when (this) {
    is AuthError.Network -> LoginMessage.NetworkError
    is AuthError.ServiceUnavailable -> LoginMessage.ServiceUnavailable
    is AuthError.TooManyRequests ->
        retryAfterSeconds?.let { LoginMessage.TooManyRequestsWait(it) } ?: LoginMessage.TooManyRequests
    else -> null
}

internal fun Throwable.toFormMessage(): LoginMessage = when (this) {
    is AuthError.EndpointNotConfigured -> LoginMessage.EndpointNotConfigured
    else -> toCommonMessage() ?: LoginMessage.UnknownError
}
