package app.velor.core.network.model

import app.velor.contract.error.ApiErrorCode
import app.velor.core.common.error.ReportableMessage

sealed class ApiError : Throwable() {

    data class Unknown(
        private val error: Throwable
    ) : ApiError() {
        override val cause = error
        override val message = error.message
    }

    class Network : ApiError(), ReportableMessage {
        override val message = "Network request failed"
    }

    class ServerUnreachable : ApiError(), ReportableMessage {
        override val message = "Server did not answer"
    }

    class EndpointNotConfigured : ApiError(), ReportableMessage {
        override val message = "BFF base URL is not configured"
    }

    class Server(
        val httpStatus: Int,
        val code: ApiErrorCode?,
        val requestId: String?,
        val details: List<ApiFieldError>,
        val retryAfterSeconds: Int?,
        val sentBearerToken: String? = null,
    ) : ApiError(), ReportableMessage {
        override val message = "BFF error: status=$httpStatus code=${code ?: "UNKNOWN"} requestId=$requestId"
    }
}
