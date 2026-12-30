package app.velor.core.network.plugin

import app.velor.contract.ApiHeaders
import app.velor.contract.ApiRoutes
import app.velor.contract.auth.ClientPlatform
import app.velor.contract.error.ApiErrorCode
import app.velor.contract.error.apiErrorCode
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvent
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.bffSyncBaseUrl
import app.velor.core.network.configureBffPlatformRequest
import app.velor.core.network.extension.readErrorResponse
import app.velor.core.network.model.ApiError
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.save
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

internal class BffPluginConfig {
    lateinit var endpointRepository: BffEndpointRepository
    lateinit var clientPlatform: ClientPlatform
    lateinit var appCheckTokenProvider: AppCheckTokenProvider
    var appCheckTimeout: Duration = 5.seconds
    var tokenProvider: AuthTokenProvider? = null
    var sessionEvents: SessionEvents? = null
    var syncBaseUrl: String = bffSyncBaseUrl
}

internal val BffPlugin = createClientPlugin("VelorBff", ::BffPluginConfig) {
    val endpointRepository = pluginConfig.endpointRepository
    val clientPlatform = pluginConfig.clientPlatform
    val appCheckTokenProvider = pluginConfig.appCheckTokenProvider
    val appCheckTimeout = pluginConfig.appCheckTimeout
    val tokenProvider = pluginConfig.tokenProvider
    val sessionEvents = pluginConfig.sessionEvents
    val syncBaseUrl = pluginConfig.syncBaseUrl

    onRequest { request, _ ->
        val direct = syncBaseUrl.isNotBlank() && request.url.build().encodedPath in syncRoutes
        val baseUrl = if (direct) syncBaseUrl else endpointRepository.getBaseUrl()
        if (baseUrl.isBlank()) throw ApiError.EndpointNotConfigured()
        val base = Url(baseUrl)
        request.url {
            protocol = base.protocol
            host = base.host
            port = base.specifiedPort
        }
        if (!request.headers.contains(ApiHeaders.REQUEST_ID)) {
            request.headers[ApiHeaders.REQUEST_ID] = Uuid.random().toString()
        }
        request.headers[ApiHeaders.CLIENT] = clientPlatform.headerValue
        if (!direct) request.configureBffPlatformRequest()
        appCheckTokenProvider.tokenOrNull(forceRefresh = false, appCheckTimeout)?.let { request.setAppCheck(it) }
        tokenProvider?.getIdToken(forceRefresh = false)?.let { request.setBearer(it) }
    }

    on(Send) { request ->
        var appCheckRetried = false
        suspend fun send(): HttpClientCall {
            val call = proceed(request).save()
            if (appCheckRetried || !call.isAppCheckFailure()) return call
            val token = appCheckTokenProvider.tokenOrNull(forceRefresh = true, appCheckTimeout)
            if (token == null || token == request.headers[ApiHeaders.APP_CHECK]) return call
            appCheckRetried = true
            request.setAppCheck(token)
            return proceed(request).save()
        }

        val call = send()
        if (tokenProvider == null || sessionEvents == null) return@on call
        when (call.unauthorizedCode()) {
            ApiErrorCode.TOKEN_EXPIRED -> {
                val rejected = request.bearerToken()
                val token = tokenProvider.getIdToken(forceRefresh = true, rejectedToken = rejected)
                if (token == null) {
                    call
                } else {
                    request.setBearer(token)
                    val retried = send()
                    if (retried.unauthorizedCode() in sessionInvalidCodes) {
                        sessionEvents.emit(SessionEvent(rejectedToken = token))
                    }
                    retried
                }
            }
            ApiErrorCode.UNAUTHENTICATED -> {
                sessionEvents.emit(SessionEvent(rejectedToken = request.bearerToken()))
                call
            }
            null -> {
                if (call.response.status == HttpStatusCode.Unauthorized) {
                    sessionEvents.emit(SessionEvent(rejectedToken = request.bearerToken()))
                }
                call
            }
            else -> call
        }
    }
}

private const val BEARER_PREFIX = "Bearer "

private val syncRoutes = setOf(ApiRoutes.SYNC_PUSH, ApiRoutes.SYNC_PULL)

private val sessionInvalidCodes = setOf(ApiErrorCode.UNAUTHENTICATED, ApiErrorCode.TOKEN_EXPIRED)

private fun HttpRequestBuilder.bearerToken(): String? =
    headers[HttpHeaders.Authorization]?.removePrefix(BEARER_PREFIX)

private fun HttpRequestBuilder.setBearer(token: String) {
    headers[HttpHeaders.Authorization] = BEARER_PREFIX + token
}

private fun HttpRequestBuilder.setAppCheck(token: String) {
    headers[ApiHeaders.APP_CHECK] = token
}

private suspend fun AppCheckTokenProvider.tokenOrNull(forceRefresh: Boolean, timeout: Duration): String? = try {
    withTimeoutOrNull(timeout) { getToken(forceRefresh) }
} catch (ignored: Throwable) {
    currentCoroutineContext().ensureActive()
    null
}

private suspend fun HttpClientCall.isAppCheckFailure(): Boolean =
    response.status == HttpStatusCode.Forbidden &&
        response.readErrorResponse()?.apiErrorCode() == ApiErrorCode.APP_CHECK_FAILED

private suspend fun HttpClientCall.unauthorizedCode(): ApiErrorCode? =
    if (response.status == HttpStatusCode.Unauthorized) response.readErrorResponse()?.apiErrorCode() else null
