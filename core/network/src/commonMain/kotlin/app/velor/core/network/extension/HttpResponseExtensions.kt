package app.velor.core.network.extension

import app.velor.contract.ApiHeaders
import app.velor.contract.error.ErrorResponse
import app.velor.contract.error.apiErrorCode
import app.velor.core.network.model.ApiError
import app.velor.core.network.model.ApiFieldError
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

private val errorJson = Json { ignoreUnknownKeys = true }

private const val BEARER_PREFIX = "Bearer "
private const val TOO_MANY_REQUESTS = 429
private const val BAD_GATEWAY = 502
private const val GATEWAY_TIMEOUT = 504

internal suspend fun HttpResponse.readErrorResponse(): ErrorResponse? = try {
    errorJson.decodeFromString(ErrorResponse.serializer(), bodyAsText())
} catch (error: CancellationException) {
    throw error
} catch (ignored: Exception) {
    null
}

internal suspend fun HttpResponse.toServerError(): ApiError.Server {
    val body = readErrorResponse()
    val code = body?.apiErrorCode()
    val statusValue = status.value
    return ApiError.Server(
        httpStatus = statusValue,
        code = code,
        requestId = body?.requestId ?: headers[ApiHeaders.REQUEST_ID],
        details = body?.details.orEmpty().map { ApiFieldError(field = it.field, code = it.code) },
        retryAfterSeconds = headers[HttpHeaders.RetryAfter]
            ?.takeIf { statusValue == TOO_MANY_REQUESTS }
            ?.trim()
            ?.toIntOrNull()
            ?.takeIf { it >= 0 },
        retryable = code?.retryable
            ?: (statusValue == TOO_MANY_REQUESTS || statusValue in BAD_GATEWAY..GATEWAY_TIMEOUT),
        sentBearerToken = request.headers[HttpHeaders.Authorization]?.removePrefix(BEARER_PREFIX),
    )
}
