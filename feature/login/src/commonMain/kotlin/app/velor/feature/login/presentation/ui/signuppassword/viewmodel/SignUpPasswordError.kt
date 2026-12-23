package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

internal sealed interface SignUpPasswordError {
    data object EmailAlreadyInUse : SignUpPasswordError
    data object WeakPassword : SignUpPasswordError
    data object Network : SignUpPasswordError
    data object EndpointNotConfigured : SignUpPasswordError
    data class TooManyRequests(val retryAfterSeconds: Int?) : SignUpPasswordError
    data object ServiceUnavailable : SignUpPasswordError
    data object Unknown : SignUpPasswordError
}
