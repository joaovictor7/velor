package app.velor.core.network.usecase

import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.util.BffBaseUrl
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.model.BffHealthResult
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * Calls `GET /health` without credentials. Checks [baseUrl] when given, so a candidate URL can be tested
 * before it is saved, and the current base URL otherwise.
 */
class CheckBffHealthUseCase(
    clientBuilder: HttpClientBuilder,
    private val endpointRepository: BffEndpointRepository,
) {
    private val client by lazy {
        clientBuilder.build {
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = TIMEOUT.inWholeMilliseconds
            }
        }
    }

    suspend operator fun invoke(baseUrl: String? = null): BffHealthResult {
        val target = if (baseUrl == null) {
            endpointRepository.getBaseUrl()
        } else {
            BffBaseUrl.normalize(baseUrl) ?: return BffHealthResult.InvalidUrl
        }
        if (target.isBlank()) return BffHealthResult.NotConfigured
        return try {
            val status = client.get("$target$HEALTH_PATH").status
            if (status.isSuccess()) BffHealthResult.Ok else BffHealthResult.Unhealthy(status.value)
        } catch (error: CancellationException) {
            throw error
        } catch (ignored: Exception) {
            BffHealthResult.Unreachable
        }
    }

    private companion object {
        const val HEALTH_PATH = "/health"
        val TIMEOUT = 5.seconds
    }
}
