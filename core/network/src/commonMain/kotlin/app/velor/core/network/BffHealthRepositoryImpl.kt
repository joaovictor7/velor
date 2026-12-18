package app.velor.core.network

import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.domain.util.BffBaseUrl
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

internal class BffHealthRepositoryImpl(
    clientBuilder: HttpClientBuilder,
    private val endpointRepository: BffEndpointRepository,
) : BffHealthRepository {
    private val client by lazy {
        clientBuilder.build {
            expectSuccess = false
            install(HttpTimeout) {
                requestTimeoutMillis = TIMEOUT.inWholeMilliseconds
            }
        }
    }

    override suspend fun check(baseUrl: String?): BffHealthResult {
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
