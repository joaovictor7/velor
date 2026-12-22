package app.velor.core.domain.model.auth

sealed class AuthError : Throwable() {

    class InvalidCredentials : AuthError()

    class EmailAlreadyInUse : AuthError()

    class WeakPassword : AuthError()

    class TooManyRequests(val retryAfterSeconds: Int?) : AuthError()

    class InvalidSession : AuthError()

    class AccountNotFound : AuthError()

    class CurrentPasswordIncorrect : AuthError()

    class PasswordNotSet : AuthError()

    class PasswordChangedSignInRequired : AuthError()

    class NoGoogleAccount : AuthError()

    class GoogleSignInUnavailable : AuthError()

    class AccountExistsWithOtherProvider : AuthError()

    class ConsentVersionMismatch : AuthError()

    class Network : AuthError()

    class EndpointNotConfigured : AuthError()

    class ServiceUnavailable : AuthError()

    class AppNotVerified : AuthError()

    class Unknown(override val cause: Throwable?) : AuthError()
}
