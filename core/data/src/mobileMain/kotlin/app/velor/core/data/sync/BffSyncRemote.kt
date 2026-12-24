package app.velor.core.data.sync

import app.velor.contract.ApiHeaders
import app.velor.contract.ApiRoutes
import app.velor.contract.error.ApiErrorCode
import app.velor.contract.sync.SyncPullResponse
import app.velor.contract.sync.SyncPushResponse
import app.velor.core.domain.finance.sync.SyncPage
import app.velor.core.domain.finance.sync.SyncPush
import app.velor.core.domain.finance.sync.SyncPushResult
import app.velor.core.domain.finance.sync.SyncRemote
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.network.BffClient
import app.velor.core.network.model.ApiError
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlin.time.Duration.Companion.seconds

private const val UNAUTHORIZED = 401
private const val UPDATE_REQUIRED = 426
private const val TOO_MANY_REQUESTS = 429

/**
 * [SyncRemote] over the BFF routes. The 401 also reaches the session layer through the [BffClient] plugin, which is
 * what ends a revoked session or a deleted account; here it only becomes [SyncRemoteException.InvalidSession].
 */
internal class BffSyncRemote(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
) : SyncRemote {

    override suspend fun push(batch: SyncPush, idempotencyKey: String): SyncPushResult {
        val request = batch.toRequest()
        val response = call {
            client.http.post(ApiRoutes.SYNC_PUSH) {
                header(ApiHeaders.IDEMPOTENCY_KEY, idempotencyKey)
                setBody(request)
            }.body<SyncPushResponse>()
        }
        return SyncPushResult(response.results.map { it.toDomain() }, response.nextCursor)
    }

    override suspend fun pull(cursor: String?, limit: Int): SyncPage {
        val response = call {
            client.http.get(ApiRoutes.SYNC_PULL) {
                cursor?.let { parameter("cursor", it) }
                parameter("limit", limit)
            }.body<SyncPullResponse>()
        }
        return response.toDomain()
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        apiHandlerUtils.errorHandler { apiCallUtils.executeApiCall(block) }
    } catch (error: ApiError) {
        throw error.toSyncException()
    }

    private fun ApiError.toSyncException(): SyncRemoteException = when (this) {
        is ApiError.Network -> SyncRemoteException.Network()
        is ApiError.ServerUnreachable -> SyncRemoteException.ServerFailure("Server did not answer")
        is ApiError.Server -> toSyncException()
        is ApiError.EndpointNotConfigured -> SyncRemoteException.ServerFailure("Endpoint not configured")
        is ApiError.Unknown -> SyncRemoteException.ServerFailure("Unexpected failure")
    }

    private fun ApiError.Server.toSyncException(): SyncRemoteException = when {
        httpStatus == UNAUTHORIZED -> SyncRemoteException.InvalidSession()
        code == ApiErrorCode.EMAIL_NOT_VERIFIED -> SyncRemoteException.EmailNotVerified()
        httpStatus == UPDATE_REQUIRED || code == ApiErrorCode.APP_UPDATE_REQUIRED ->
            SyncRemoteException.UpdateRequired()
        httpStatus == TOO_MANY_REQUESTS || code == ApiErrorCode.RATE_LIMITED ->
            SyncRemoteException.TooManyRequests(retryAfterSeconds?.seconds)
        code == ApiErrorCode.IDEMPOTENCY_KEY_REUSED -> SyncRemoteException.KeyReused()
        else -> SyncRemoteException.ServerFailure("Sync route answered $httpStatus ${code ?: "UNKNOWN"}")
    }
}
