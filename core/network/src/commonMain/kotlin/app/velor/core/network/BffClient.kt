package app.velor.core.network

import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.plugin.BffPlugin
import io.ktor.client.HttpClient

class BffClient(
    private val clientBuilder: HttpClientBuilder,
    private val endpointRepository: BffEndpointRepository,
    private val tokenProvider: AuthTokenProvider,
    private val sessionEvents: SessionEvents,
) {
    val http: HttpClient by lazy {
        clientBuilder.build {
            install(BffPlugin) {
                endpointRepository = this@BffClient.endpointRepository
                tokenProvider = this@BffClient.tokenProvider
                sessionEvents = this@BffClient.sessionEvents
            }
        }
    }
}
