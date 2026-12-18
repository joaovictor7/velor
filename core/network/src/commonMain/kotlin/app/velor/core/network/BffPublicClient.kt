package app.velor.core.network

import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.network.extension.toClientPlatform
import app.velor.core.network.plugin.BffPlugin
import io.ktor.client.HttpClient

/** Client of the BFF routes that take no credential (sign-in, sign-up, refresh, password reset). */
class BffPublicClient(
    private val clientBuilder: HttpClientBuilder,
    private val endpointRepository: BffEndpointRepository,
    private val buildConfigProvider: BuildConfigProvider,
) {
    val http: HttpClient by lazy {
        clientBuilder.build {
            install(BffPlugin) {
                endpointRepository = this@BffPublicClient.endpointRepository
                clientPlatform = buildConfigProvider.buildConfig.toClientPlatform()
            }
        }
    }
}
