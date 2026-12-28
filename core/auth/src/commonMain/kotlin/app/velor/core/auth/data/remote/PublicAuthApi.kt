package app.velor.core.auth.data.remote

import app.velor.contract.ApiHeaders
import app.velor.contract.ApiRoutes
import app.velor.contract.auth.AuthSessionResponse
import app.velor.contract.auth.GoogleSignInRequest
import app.velor.contract.auth.PasswordResetRequest
import app.velor.contract.auth.RefreshRequest
import app.velor.contract.auth.SignInRequest
import app.velor.contract.auth.SignUpRequest
import app.velor.contract.consent.ConsentVersionDto
import app.velor.core.network.BffPublicClient
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody

internal class PublicAuthApi(
    private val client: BffPublicClient,
    private val apiCallUtils: ApiCallUtils,
    private val apiHandlerUtils: ApiHandlerUtils,
) {

    suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
        accepted: List<ConsentVersionDto>,
        keepSignedIn: Boolean,
    ) = request {
        client.http.post(ApiRoutes.AUTH_SIGN_UP) {
            keepSignedIn(keepSignedIn)
            setBody(SignUpRequest(displayName, email, password, accepted))
        }.body<AuthSessionResponse>()
    }

    suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = request {
        client.http.post(ApiRoutes.AUTH_SIGN_IN) {
            keepSignedIn(keepSignedIn)
            setBody(SignInRequest(email, password))
        }.body<AuthSessionResponse>()
    }

    suspend fun signInWithGoogle(idToken: String, nonce: String, keepSignedIn: Boolean) = request {
        client.http.post(ApiRoutes.AUTH_GOOGLE) {
            keepSignedIn(keepSignedIn)
            setBody(GoogleSignInRequest(idToken, nonce))
        }.body<AuthSessionResponse>()
    }

    suspend fun refresh(refreshToken: String?) = request {
        client.http.post(ApiRoutes.AUTH_REFRESH) { refreshToken?.let { setBody(RefreshRequest(it)) } }
            .body<AuthSessionResponse>()
    }

    suspend fun signOut() = request {
        client.http.post(ApiRoutes.AUTH_SIGN_OUT)
        Unit
    }

    suspend fun sendPasswordReset(email: String) = request {
        client.http.post(ApiRoutes.AUTH_PASSWORD_RESET) { setBody(PasswordResetRequest(email)) }
        Unit
    }

    private fun HttpRequestBuilder.keepSignedIn(keep: Boolean) {
        if (keep) header(ApiHeaders.KEEP_SIGNED_IN, "true")
    }

    private suspend fun <T> request(call: suspend () -> T): T =
        apiHandlerUtils.errorHandler { apiCallUtils.executeApiCall(call) }
}
