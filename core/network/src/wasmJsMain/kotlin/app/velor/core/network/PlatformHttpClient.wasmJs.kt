package app.velor.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.HttpResponseValidator
import kotlinx.io.IOException

private const val FETCH_FAILURE = "Fail to fetch"

internal actual fun createPlatformHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(Js) {
        config()
        convertFetchFailures()
    }

// Ktor's wasm engine reports a rejected fetch as a plain kotlin.Error, which no caller treats as a network failure.
internal fun HttpClientConfig<*>.convertFetchFailures() {
    HttpResponseValidator {
        handleResponseExceptionWithRequest { cause, _ ->
            if (cause is Error && cause.message == FETCH_FAILURE) throw IOException(FETCH_FAILURE, cause)
        }
    }
}
