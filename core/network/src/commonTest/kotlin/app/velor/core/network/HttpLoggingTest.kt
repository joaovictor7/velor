package app.velor.core.network

import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.testing.BaseTest
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HttpLoggingTest : BaseTest() {

    private val lines = mutableListOf<String>()

    @Test
    fun `a route nobody listed logs only the method the path and the status`() = runTest {
        val client = client(release = false, status = HttpStatusCode.OK, body = """{"amount":"$BODY"}""")
        capture()

        client.get("http://bff.test/v1/sync?token=$QUERY") { header(HttpHeaders.Authorization, "Bearer $AUTH") }

        assertEquals(listOf("GET /v1/sync -> 200"), lines)
    }

    @Test
    fun `the login route logs no body and no credential`() = runTest {
        val client = client(release = false, status = HttpStatusCode.OK, body = """{"idToken":"$BODY"}""")
        capture()

        client.post("http://bff.test/v1/auth/login") {
            setBody(TextContent("""{"password":"$PASSWORD"}""", ContentType.Application.Json))
        }

        assertEquals(listOf("POST /v1/auth/login -> 200"), lines)
    }

    @Test
    fun `a failed login logs the status and nothing else`() = runTest {
        val client = client(release = false, status = HttpStatusCode.Unauthorized, body = """{"detail":"$BODY"}""")
        capture()

        assertFailsWith<Exception> {
            client.post("http://bff.test/v1/auth/login") {
                setBody(TextContent("""{"password":"$PASSWORD"}""", ContentType.Application.Json))
            }
        }

        assertEquals(listOf("POST /v1/auth/login -> 401"), lines)
    }

    @Test
    fun `the listed health route also logs its body`() = runTest {
        val client = client(release = false, status = HttpStatusCode.OK, body = """{"status":"up"}""")
        capture()

        client.get("http://bff.test/health")

        assertEquals(listOf("GET /health -> 200", """GET /health response body: {"status":"up"}"""), lines)
    }

    @Test
    fun `the listed route still lets the caller read the body`() = runTest {
        val client = client(release = false, status = HttpStatusCode.OK, body = "up")
        capture()

        val text = client.get("http://bff.test/health").bodyAsText()

        assertEquals("up", text)
    }

    @Test
    fun `a release build logs nothing`() = runTest {
        val client = client(release = true, status = HttpStatusCode.OK, body = BODY)
        capture()

        client.get("http://bff.test/health")
        client.get("http://bff.test/v1/sync")

        assertTrue(lines.isEmpty())
        assertFalse(lines.any { BODY in it })
    }

    private fun capture() {
        Logger.setLogWriters(
            object : LogWriter() {
                override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                    lines += message
                }
            }
        )
        Logger.setMinSeverity(Severity.Verbose)
    }

    private fun client(release: Boolean, status: HttpStatusCode, body: String): HttpClient {
        val engine = MockEngine {
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val provider = object : BuildConfigProvider {
            override val buildConfig = BuildConfigModel(
                applicationId = "app.velor.test",
                versionName = "1",
                versionCode = 1,
                buildType = if (release) BuildType.RELEASE else BuildType.DEBUG,
                flavor = Flavor.DEVELOP,
                platform = "android",
                osVersion = "1",
            )
        }
        return object : HttpClientBuilder(provider) {
            override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
        }.build {}
    }

    private companion object {
        const val BODY = "BODY-MARKER-31"
        const val QUERY = "QUERY-MARKER-32"
        const val AUTH = "AUTH-MARKER-33"
        const val PASSWORD = "PASSWORD-MARKER-34"
    }
}
