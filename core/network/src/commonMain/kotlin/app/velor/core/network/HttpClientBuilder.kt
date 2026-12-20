package app.velor.core.network

import app.velor.core.common.serialization.velorJson
import app.velor.core.domain.provider.BuildConfigProvider
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

open class HttpClientBuilder(
    private val buildConfigProvider: BuildConfigProvider,
) {
    private val httpClient by lazy {
        createClient {
            expectSuccess = true
            defaultRequest {
                contentType(ContentType.Application.Json)
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 20.seconds.inWholeMilliseconds
            }
            install(ContentNegotiation) {
                json(Json(from = velorJson) {
                    prettyPrint = true
                    isLenient = true
                })
            }
            if (!buildConfigProvider.buildConfig.isRelease) {
                install(RouteLogging) {
                    bodyPaths = LOGGED_BODY_PATHS
                }
            }
        }
    }

    protected open fun createClient(config: HttpClientConfig<*>.() -> Unit): HttpClient =
        createPlatformHttpClient(config)

    private val String.scapeCharacterTreatment
        get() = takeIf { it.isBlank() || it.endsWith(SCAPE_CHARACTER) } ?: plus(SCAPE_CHARACTER)

    fun build(configure: HttpClientConfig<*>.() -> Unit): HttpClient = httpClient.config(configure)

    fun build(apiSetting: ApiSetting) = httpClient.config {
        defaultRequest {
            url {
                url(apiSetting.url.scapeCharacterTreatment)
                appendPathSegments(apiSetting.path.scapeCharacterTreatment)
                if (apiSetting.port != 0) port = apiSetting.port
                apiSetting.queryParameters.forEach {
                    parameters.append(it.key, it.value)
                }
            }
            headers {
                apiSetting.headers.forEach {
                    append(it.key, it.value)
                }
            }
        }
    }

    private companion object {
        const val SCAPE_CHARACTER = "/"
        val LOGGED_BODY_PATHS = setOf("/health")
    }
}
