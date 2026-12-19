package app.velor.core.network

import app.velor.core.common.serialization.velorJson
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.testing.BaseTest
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class DecodingErrorTest : BaseTest() {

    @Test
    fun `decoding a truncated body with the app json leaves no excerpt in the message`() {
        val error = assertFailsWith<Exception> {
            velorJson.decodeFromString(JsonObject.serializer(), """{"refreshToken": "$MARKER"""")
        }

        assertFalse(everyMessage(error).any { MARKER in it })
    }

    @Test
    fun `a malformed response read through the client leaves no excerpt in any message`() = runTest {
        val engine = MockEngine {
            respond("""{"refreshToken": "$MARKER"""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val provider = object : BuildConfigProvider {
            override val buildConfig = BuildConfigModel(
                applicationId = "app.velor.test",
                versionName = "1",
                versionCode = 1,
                buildType = BuildType.RELEASE,
                flavor = Flavor.PRODUCTION,
                platform = "android",
                osVersion = "1",
            )
        }
        val client = object : HttpClientBuilder(provider) {
            override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
        }.build {}

        val error = assertFailsWith<Exception> { client.get("http://bff.test/v1/me").body<JsonObject>() }

        assertFalse(everyMessage(error).any { MARKER in it })
    }

    private fun everyMessage(error: Throwable) =
        generateSequence(error) { it.cause }.take(10).flatMap { sequenceOf(it.message.orEmpty(), it.toString()) }.toList()

    private companion object {
        const val MARKER = "TOKEN-MARKER-91"
    }
}
