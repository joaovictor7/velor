package app.velor.core.network

import io.ktor.client.request.HttpRequestBuilder

internal expect val bffSyncBaseUrl: String

internal expect fun HttpRequestBuilder.configureBffPlatformRequest()
