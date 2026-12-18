package app.velor.core.network

import io.ktor.client.request.HttpRequestBuilder

internal expect fun HttpRequestBuilder.configureBffPlatformRequest()
