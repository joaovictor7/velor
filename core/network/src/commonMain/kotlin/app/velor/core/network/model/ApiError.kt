package app.velor.core.network.model

import app.velor.contract.error.ApiErrorCode

sealed class ApiError : Throwable() {

    data class Unknown(
        private val error: Throwable
    ) : ApiError() {
        override val cause = error
        override val message = error.message
    }

    class Network : ApiError() {
        override val message = "Network request failed"
    }

    class EndpointNotConfigured : ApiError() {
        override val message = "BFF base URL is not configured"
    }

    class Server(
        val httpStatus: Int,
        val code: ApiErrorCode?,
        val requestId: String?,
        val details: List<ApiFieldError>,
        val retryAfterSeconds: Int?,
        val retryable: Boolean,
        val sentBearerToken: String? = null,
    ) : ApiError() {
        override val message = "BFF error: status=$httpStatus code=${code ?: "UNKNOWN"} requestId=$requestId"
    }
}
