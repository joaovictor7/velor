package app.velor.core.network.plugin

import app.velor.contract.ApiHeaders
import app.velor.contract.auth.ClientPlatform
import app.velor.contract.error.ApiErrorCode
import app.velor.contract.error.apiErrorCode
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvent
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.configureBffPlatformRequest
import app.velor.core.network.extension.readErrorResponse
import app.velor.core.network.model.ApiError
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.save
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class BffPluginConfig {
    lateinit var endpointRepository: BffEndpointRepository
    lateinit var clientPlatform: ClientPlatform
    var tokenProvider: AuthTokenProvider? = null
    var sessionEvents: SessionEvents? = null
}

@OptIn(ExperimentalUuidApi::class)
internal val BffPlugin = createClientPlugin("VelorBff", ::BffPluginConfig) {
    val endpointRepository = pluginConfig.endpointRepository
    val clientPlatform = pluginConfig.clientPlatform
    val tokenProvider = pluginConfig.tokenProvider
    val sessionEvents = pluginConfig.sessionEvents

    onRequest { request, _ ->
        val baseUrl = endpointRepository.getBaseUrl()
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
        request.configureBffPlatformRequest()
        tokenProvider?.getIdToken(forceRefresh = false)?.let { request.setBearer(it) }
    }

    on(Send) { request ->
        if (tokenProvider == null || sessionEvents == null) return@on proceed(request)
        val call = proceed(request).save()
        when (call.unauthorizedCode()) {
            ApiErrorCode.TOKEN_EXPIRED -> {
                val rejected = request.bearerToken()
                val token = tokenProvider.getIdToken(forceRefresh = true, rejectedToken = rejected)
                if (token == null) {
                    call
                } else {
                    request.setBearer(token)
                    val retried = proceed(request).save()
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

private val sessionInvalidCodes = setOf(ApiErrorCode.UNAUTHENTICATED, ApiErrorCode.TOKEN_EXPIRED)

private fun HttpRequestBuilder.bearerToken(): String? =
    headers[HttpHeaders.Authorization]?.removePrefix(BEARER_PREFIX)

private fun HttpRequestBuilder.setBearer(token: String) {
    headers[HttpHeaders.Authorization] = BEARER_PREFIX + token
}

private suspend fun HttpClientCall.unauthorizedCode(): ApiErrorCode? =
    if (response.status == HttpStatusCode.Unauthorized) response.readErrorResponse()?.apiErrorCode() else null
