package app.velor.core.auth.data.mapper

import app.velor.contract.error.ApiErrorCode
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.network.model.ApiError
import kotlin.coroutines.cancellation.CancellationException

private const val INVALID_CREDENTIALS = "INVALID_CREDENTIALS"
private const val EMAIL_ALREADY_IN_USE = "EMAIL_ALREADY_IN_USE"
private const val WEAK_PASSWORD = "WEAK_PASSWORD"
private const val INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN"
private const val RATE_LIMITED = "RATE_LIMITED"
private const val TOO_MANY_REQUESTS = 429

internal fun ApiError.toAuthError(): AuthError = when (this) {
    is ApiError.Network -> AuthError.Network()
    is ApiError.EndpointNotConfigured -> AuthError.EndpointNotConfigured()
    is ApiError.Server -> serverToAuthError()
    is ApiError.Unknown -> AuthError.Unknown(this)
}

private fun ApiError.Server.serverToAuthError(): AuthError {
    val key = rawCode ?: code?.name
    return when {
        key == INVALID_CREDENTIALS -> AuthError.InvalidCredentials()
        key == EMAIL_ALREADY_IN_USE -> AuthError.EmailAlreadyInUse()
        key == WEAK_PASSWORD -> AuthError.WeakPassword()
        key == INVALID_REFRESH_TOKEN -> AuthError.InvalidSession()
        code == ApiErrorCode.UNAUTHENTICATED || code == ApiErrorCode.TOKEN_EXPIRED -> AuthError.InvalidSession()
        key == RATE_LIMITED || httpStatus == TOO_MANY_REQUESTS -> AuthError.TooManyRequests(retryAfterSeconds)
        else -> AuthError.Unknown(this)
    }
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
