package app.velor.core.network

import io.ktor.client.engine.js.fetchOptions
import io.ktor.client.request.HttpRequestBuilder
import org.w3c.fetch.INCLUDE
import org.w3c.fetch.RequestCredentials

// The refresh token of the web client is an HttpOnly cookie, so the BFF requests must carry credentials.
internal actual fun HttpRequestBuilder.configureBffPlatformRequest() {
    fetchOptions { credentials = RequestCredentials.INCLUDE }
}
