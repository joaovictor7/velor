package app.velor.core.domain.model.auth

sealed interface GoogleCredentialResult {

    class Success(val idToken: String, val nonce: String) : GoogleCredentialResult {
        override fun toString() = "Success"
    }

    data object Cancelled : GoogleCredentialResult

    data object NoGoogleAccount : GoogleCredentialResult

    data object Unavailable : GoogleCredentialResult

    class Failure(val cause: Throwable?) : GoogleCredentialResult
}
