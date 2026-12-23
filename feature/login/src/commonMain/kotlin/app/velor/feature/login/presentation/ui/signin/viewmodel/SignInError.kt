package app.velor.feature.login.presentation.ui.signin.viewmodel

internal sealed interface SignInError {
    data object InvalidCredentials : SignInError
    data object Network : SignInError
    data object EndpointNotConfigured : SignInError
    data class TooManyRequests(val retryAfterSeconds: Int?) : SignInError
    data object ServiceUnavailable : SignInError
    data object Unknown : SignInError
}
