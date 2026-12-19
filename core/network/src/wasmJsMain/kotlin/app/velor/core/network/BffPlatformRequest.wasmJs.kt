package app.velor.core.network

import io.ktor.client.fetchOptions
import io.ktor.client.request.HttpRequestBuilder
import kotlin.js.ExperimentalWasmJsInterop

// The refresh token of the web client is an HttpOnly cookie, so the BFF requests must carry credentials.
@OptIn(ExperimentalWasmJsInterop::class)
internal actual fun HttpRequestBuilder.configureBffPlatformRequest() {
    fetchOptions { credentials = "include".toJsString() }
}
