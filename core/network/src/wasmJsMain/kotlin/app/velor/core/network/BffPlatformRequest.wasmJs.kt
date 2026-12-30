package app.velor.core.network

import app.velor.core.domain.config.WebBuildConfig
import io.ktor.client.fetchOptions
import io.ktor.client.request.HttpRequestBuilder
import kotlin.js.ExperimentalWasmJsInterop

internal actual val bffSyncBaseUrl: String = WebBuildConfig.BFF_SYNC_URL

@OptIn(ExperimentalWasmJsInterop::class)
internal actual fun HttpRequestBuilder.configureBffPlatformRequest() {
    fetchOptions { credentials = "include".toJsString() }
}
