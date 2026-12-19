package app.velor.core.network

import app.velor.core.domain.provider.BuildConfigProvider
import co.touchlab.kermit.Logger as KermitLogger
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.appendPathSegments
import io.ktor.http.encodedPath
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

private object KermitKtorLogger : Logger {
    private val logger = KermitLogger.withTag("Ktor")

    override fun log(message: String) {
        logger.d { message }
    }
}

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
                json(Json {
                    prettyPrint = true
                    isLenient = true
                    ignoreUnknownKeys = true
                })
            }
            if (!buildConfigProvider.buildConfig.isRelease) {
                install(Logging) {
                    logger = KermitKtorLogger
                    level = LogLevel.ALL
                    filter { request ->
                        request.url.encodedPath.let { path -> LOG_EXCLUDED_PATHS.none { path.contains(it) } }
                    }
                    sanitizeHeader { header -> header == HttpHeaders.Authorization }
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
        const val AUTH_PATH = "/v1/auth/"
        const val ME_PATH = "/v1/me"
        const val INSTITUTIONS_PATH = "/v1/institutions"
        val LOG_EXCLUDED_PATHS = listOf(AUTH_PATH, ME_PATH, INSTITUTIONS_PATH)
    }
}
