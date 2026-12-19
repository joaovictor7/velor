package app.velor.core.network

import co.touchlab.kermit.Logger
import io.ktor.client.call.save
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.bodyAsText
import io.ktor.http.content.TextContent
import kotlin.coroutines.cancellation.CancellationException

internal class RouteLoggingConfig {
    var bodyPaths: Set<String> = emptySet()
    var log: (String) -> Unit = { message -> Logger.withTag("Ktor").d { message } }
}

internal val RouteLogging = createClientPlugin("RouteLogging", ::RouteLoggingConfig) {
    val bodyPaths = pluginConfig.bodyPaths
    val log = pluginConfig.log

    on(Send) { request ->
        val path = request.url.build().encodedPath
        val line = "${request.method.value} $path"
        val withBody = path in bodyPaths
        if (withBody) (request.body as? TextContent)?.let { log("$line request body: ${it.text}") }
        try {
            val call = proceed(request).let { if (withBody) it.save() else it }
            log("$line -> ${call.response.status.value}")
            if (withBody) log("$line response body: ${call.response.bodyAsText()}")
            call
        } catch (error: CancellationException) {
            throw error
        } catch (error: ResponseException) {
            log("$line -> ${error.response.status.value}")
            throw error
        } catch (error: Throwable) {
            log("$line failed: ${error::class.simpleName}")
            throw error
        }
    }
}
