package app.velor.core.network

import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.extension.toClientPlatform
import app.velor.core.network.plugin.BffPlugin
import io.ktor.client.HttpClient

/** Client of the authenticated BFF routes: sends the Bearer token and renews it once on `TOKEN_EXPIRED`. */
class BffClient(
    private val clientBuilder: HttpClientBuilder,
    private val endpointRepository: BffEndpointRepository,
    private val tokenProvider: AuthTokenProvider,
    private val sessionEvents: SessionEvents,
    private val buildConfigProvider: BuildConfigProvider,
    private val appCheckTokenProvider: AppCheckTokenProvider,
) {
    val http: HttpClient by lazy {
        clientBuilder.build {
            install(BffPlugin) {
                endpointRepository = this@BffClient.endpointRepository
                clientPlatform = buildConfigProvider.buildConfig.toClientPlatform()
                appCheckTokenProvider = this@BffClient.appCheckTokenProvider
                tokenProvider = this@BffClient.tokenProvider
                sessionEvents = this@BffClient.sessionEvents
            }
        }
    }
}
