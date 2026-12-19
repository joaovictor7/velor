package app.velor.core.auth.data.remote

import app.velor.contract.ApiRoutes
import app.velor.core.network.BffClient
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.request.post

internal class SecuredAuthApi(
    private val client: BffClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
) {

    suspend fun sendVerification() = request {
        client.http.post(ApiRoutes.AUTH_VERIFICATION)
        Unit
    }

    suspend fun signOut() = request {
        client.http.post(ApiRoutes.AUTH_SIGN_OUT)
        Unit
    }

    private suspend fun <T> request(call: suspend () -> T): T =
        apiHandlerUtils.errorHandler { apiCallUtils.executeApiCall(call) }
}
