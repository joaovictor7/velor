package app.velor.core.auth.data.mapper

import app.velor.contract.error.ApiErrorCode
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.network.model.ApiError
import kotlin.coroutines.cancellation.CancellationException

private const val TOO_MANY_REQUESTS = 429
private const val UNAUTHORIZED = 401
private val SERVER_ERRORS = 500..599

internal fun ApiError.toAuthError(): AuthError = when (this) {
    is ApiError.Network -> AuthError.Network()
    is ApiError.ServerUnreachable -> AuthError.ServiceUnavailable()
    is ApiError.EndpointNotConfigured -> AuthError.EndpointNotConfigured()
    is ApiError.Server -> serverToAuthError()
    is ApiError.Unknown -> AuthError.Unknown(this)
}

private fun ApiError.Server.serverToAuthError(): AuthError = when {
    code == ApiErrorCode.INVALID_CREDENTIALS -> AuthError.InvalidCredentials()
    code == ApiErrorCode.EMAIL_ALREADY_IN_USE -> AuthError.EmailAlreadyInUse()
    code == ApiErrorCode.WEAK_PASSWORD -> AuthError.WeakPassword()
    code == ApiErrorCode.CURRENT_PASSWORD_INCORRECT -> AuthError.CurrentPasswordIncorrect()
    code == ApiErrorCode.PASSWORD_NOT_SET -> AuthError.PasswordNotSet()
    code == ApiErrorCode.PASSWORD_CHANGED_SIGN_IN_REQUIRED -> AuthError.PasswordChangedSignInRequired()
    code == ApiErrorCode.ACCOUNT_EXISTS_WITH_OTHER_PROVIDER -> AuthError.AccountExistsWithOtherProvider()
    code == ApiErrorCode.ACCOUNT_NOT_FOUND -> AuthError.AccountNotFound()
    code == ApiErrorCode.INVALID_REFRESH_TOKEN -> AuthError.InvalidSession()
    code == ApiErrorCode.UNAUTHENTICATED || code == ApiErrorCode.TOKEN_EXPIRED -> AuthError.InvalidSession()
    code == ApiErrorCode.RATE_LIMITED || httpStatus == TOO_MANY_REQUESTS -> AuthError.TooManyRequests(retryAfterSeconds)
    code == ApiErrorCode.SERVICE_UNAVAILABLE -> AuthError.ServiceUnavailable()
    code == ApiErrorCode.APP_CHECK_FAILED -> AuthError.AppNotVerified()
    code == null && httpStatus == UNAUTHORIZED -> AuthError.InvalidSession()
    code == null && httpStatus in SERVER_ERRORS -> AuthError.ServiceUnavailable()
    else -> AuthError.Unknown(this)
}

internal suspend fun <T> mapAuthErrors(block: suspend () -> T): T = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (error: AuthError) {
    throw error
} catch (error: ApiError) {
    throw error.toAuthError()
} catch (error: Exception) {
    throw AuthError.Unknown(error)
}
