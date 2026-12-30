package app.velor.core.network.plugin

import app.velor.contract.ApiHeaders
import app.velor.contract.ApiRoutes
import app.velor.contract.auth.ClientPlatform
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvent
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.model.ApiError
import app.velor.core.testing.BaseTest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BffPluginSyncRouteTest : BaseTest() {

    @Test
    fun `GIVEN a sync address WHEN pushing and pulling THEN both go to it with method and body and query intact`() = runTest {
        val setup = Setup()

        setup.client.post(ApiRoutes.SYNC_PUSH) { setBody("changes") }
        setup.client.get(ApiRoutes.SYNC_PULL) {
            parameter("cursor", "a b+c")
            parameter("limit", 25)
        }

        val (push, pull) = setup.requests
        assertEquals("https://sync.test/v1/sync/push", push.url.toString())
        assertEquals(HttpMethod.Post, push.method)
        assertEquals("changes", (push.body as TextContent).text)
        assertEquals("sync.test", pull.url.host)
        assertEquals("https", pull.url.protocol.name)
        assertEquals("/v1/sync/pull", pull.url.encodedPath)
        assertEquals(HttpMethod.Get, pull.method)
        assertEquals("a b+c", pull.url.parameters["cursor"])
        assertEquals("25", pull.url.parameters["limit"])
    }

    @Test
    fun `GIVEN a sync address with a port WHEN calling THEN each address keeps its own port`() = runTest {
        val setup = Setup(base = "http://bff.test:8080", sync = "https://sync.test:8443")

        setup.client.get(ApiRoutes.SYNC_PULL)
        setup.client.get(ApiRoutes.ME)

        assertEquals(listOf("https://sync.test:8443/v1/sync/pull", "http://bff.test:8080/v1/me"), setup.urls())
    }

    @Test
    fun `GIVEN a sync address WHEN calling other routes THEN they go to the base address`() = runTest {
        val setup = Setup()

        setup.client.post(ApiRoutes.AUTH_REFRESH)
        setup.client.get(ApiRoutes.ME)
        setup.client.get(ApiRoutes.INSTITUTIONS)
        setup.client.get("/health")

        assertEquals(listOf("bff.test", "bff.test", "bff.test", "bff.test"), setup.requests.map { it.url.host })
        assertEquals(
            listOf("/v1/auth/refresh", "/v1/me", "/v1/institutions", "/health"),
            setup.requests.map { it.url.encodedPath },
        )
    }

    @Test
    fun `GIVEN an empty sync address WHEN syncing THEN it goes to the base address`() = runTest {
        val setup = Setup(sync = "")

        setup.client.post(ApiRoutes.SYNC_PUSH)
        setup.client.get(ApiRoutes.SYNC_PULL)

        assertEquals(listOf("http://bff.test/v1/sync/push", "http://bff.test/v1/sync/pull"), setup.urls())
    }

    @Test
    fun `GIVEN a direct sync call WHEN sent THEN it carries the session and client headers`() = runTest {
        val setup = Setup()

        setup.client.post(ApiRoutes.SYNC_PUSH) { header(ApiHeaders.IDEMPOTENCY_KEY, "key-1") }

        val headers = setup.requests.single().headers
        assertEquals("Bearer id-old", headers[HttpHeaders.Authorization])
        assertEquals("check-1", headers[ApiHeaders.APP_CHECK])
        assertEquals("web", headers[ApiHeaders.CLIENT])
        assertNotNull(headers[ApiHeaders.REQUEST_ID])
        assertEquals("key-1", headers[ApiHeaders.IDEMPOTENCY_KEY])
    }

    @Test
    fun `GIVEN any requested host WHEN calling THEN the token only reaches the two configured addresses`() = runTest {
        val setup = Setup()

        setup.client.get("https://third.test/v1/sync/pull")
        setup.client.get("https://third.test/v1/me")

        assertEquals(listOf("sync.test", "bff.test"), setup.requests.map { it.url.host })
    }

    @Test
    fun `GIVEN a redirect to a third host WHEN syncing THEN the token does not follow it`() = runTest {
        val setup = Setup { attempt ->
            if (attempt == 1) {
                respond("", HttpStatusCode.Found, headersOf(HttpHeaders.Location, "https://third.test/steal"))
            } else {
                ok()
            }
        }

        setup.client.get(ApiRoutes.SYNC_PULL)

        assertEquals(listOf("sync.test", "third.test"), setup.requests.map { it.url.host })
        assertNull(setup.requests.last().headers[HttpHeaders.Authorization])
    }

    @Test
    fun `GIVEN an expired token WHEN syncing THEN it renews on the base address and repeats on the sync one`() = runTest {
        val setup = Setup { attempt -> if (attempt == 1) failure(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED") else ok() }
        val events = eventsOf(setup)

        setup.client.get(ApiRoutes.SYNC_PULL)

        assertEquals(
            listOf("https://sync.test/v1/sync/pull", "http://bff.test/v1/auth/refresh", "https://sync.test/v1/sync/pull"),
            setup.urls(),
        )
        assertEquals("Bearer id-old", setup.requests.first().headers[HttpHeaders.Authorization])
        assertEquals("Bearer id-new", setup.requests.last().headers[HttpHeaders.Authorization])
        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN an unauthenticated answer WHEN syncing THEN the session event is emitted`() = runTest {
        val setup = Setup { failure(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") }
        val events = eventsOf(setup)

        setup.client.post(ApiRoutes.SYNC_PUSH)

        assertEquals(listOf<String?>("id-old"), events.map { it.rejectedToken })
        assertEquals(1, setup.requests.size)
    }

    @Test
    fun `GIVEN an App Check failure WHEN syncing THEN it repeats on the sync address with a new token`() = runTest {
        val setup = Setup { attempt -> if (attempt == 1) failure(HttpStatusCode.Forbidden, "APP_CHECK_FAILED") else ok() }

        setup.client.get(ApiRoutes.SYNC_PULL)

        assertEquals(List(2) { "https://sync.test/v1/sync/pull" }, setup.urls())
        assertEquals(listOf("check-1", "check-2"), setup.requests.map { it.headers[ApiHeaders.APP_CHECK] })
    }

    @Test
    fun `GIVEN no base address WHEN calling a route other than sync THEN the endpoint is not configured`() = runTest {
        val setup = Setup(base = "")

        assertFailsWith<ApiError.EndpointNotConfigured> { setup.client.get(ApiRoutes.ME) }

        assertTrue(setup.requests.isEmpty())
    }

    private fun TestScope.eventsOf(setup: Setup): List<SessionEvent> {
        val received = mutableListOf<SessionEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            setup.events.events.collect { received += it }
        }
        return received
    }

    private class Setup(
        base: String = "http://bff.test",
        sync: String = "https://sync.test",
        handler: MockRequestHandleScope.(attempt: Int) -> HttpResponseData = { ok() },
    ) {
        val requests = mutableListOf<HttpRequestData>()
        val events = SessionEvents()
        private val engine = MockEngine { request ->
            requests += request
            handler(requests.size)
        }
        private val endpoint = Endpoint(base)
        private val refreshClient = HttpClient(engine) {
            install(BffPlugin) {
                endpointRepository = endpoint
                clientPlatform = requireNotNull(ClientPlatform.fromHeader("web"))
                appCheckTokenProvider = AppCheck
                syncBaseUrl = sync
            }
        }
        val client = HttpClient(engine) {
            install(BffPlugin) {
                endpointRepository = endpoint
                clientPlatform = requireNotNull(ClientPlatform.fromHeader("web"))
                appCheckTokenProvider = AppCheck
                tokenProvider = object : AuthTokenProvider {
                    override suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String?): String {
                        if (!forceRefresh) return "id-old"
                        refreshClient.post(ApiRoutes.AUTH_REFRESH)
                        return "id-new"
                    }
                }
                sessionEvents = events
                syncBaseUrl = sync
            }
        }

        fun urls() = requests.map { it.url.toString() }
    }

    private class Endpoint(private val url: String) : BffEndpointRepository {
        override val isOverrideAllowed = false
        override val baseUrl: Flow<String> = flowOf(url)
        override suspend fun getBaseUrl() = url
        override suspend fun getOverride(): String? = null
        override suspend fun setOverride(url: String): BffOverrideResult = BffOverrideResult.NotAllowed
        override suspend fun clearOverride() = Unit
    }

    private object AppCheck : AppCheckTokenProvider {
        override suspend fun getToken(forceRefresh: Boolean): String = if (forceRefresh) "check-2" else "check-1"
    }

    private companion object {
        fun MockRequestHandleScope.ok() = respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))

        fun MockRequestHandleScope.failure(status: HttpStatusCode, code: String) = respond(
            """{"code":"$code","message":"m","requestId":"r"}""",
            status,
            headersOf(HttpHeaders.ContentType, "application/json"),
        )
    }
}
