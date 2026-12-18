package app.velor.core.auth.data.remote

import app.velor.core.auth.data.remote.dto.AuthSessionResponse
import app.velor.core.auth.data.remote.dto.PasswordResetRequest
import app.velor.core.auth.data.remote.dto.RefreshRequest
import app.velor.core.auth.data.remote.dto.SignInRequest
import app.velor.core.auth.data.remote.dto.SignUpRequest
import app.velor.core.network.BffPublicClient
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody

internal class PublicAuthApi(
    private val client: BffPublicClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
) {

    suspend fun signUp(displayName: String, email: String, password: String) = request {
        client.http.post(AuthRoutes.SIGN_UP) { setBody(SignUpRequest(displayName, email, password)) }
            .body<AuthSessionResponse>()
    }

    suspend fun signIn(email: String, password: String) = request {
        client.http.post(AuthRoutes.SIGN_IN) { setBody(SignInRequest(email, password)) }.body<AuthSessionResponse>()
    }

    suspend fun refresh(refreshToken: String?) = request {
        client.http.post(AuthRoutes.REFRESH) { refreshToken?.let { setBody(RefreshRequest(it)) } }
            .body<AuthSessionResponse>()
    }

    suspend fun sendPasswordReset(email: String) = request {
        client.http.post(AuthRoutes.PASSWORD_RESET) { setBody(PasswordResetRequest(email)) }
        Unit
    }

    private suspend fun <T> request(call: suspend () -> T): T =
        apiHandlerUtils.errorHandler { apiCallUtils.executeApiCall(call) }
}
