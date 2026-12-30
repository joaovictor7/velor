package app.velor.core.network

import io.ktor.client.request.HttpRequestBuilder

internal actual val bffSyncBaseUrl: String = ""

internal actual fun HttpRequestBuilder.configureBffPlatformRequest() = Unit
