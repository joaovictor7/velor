package app.velor.core.network.plugin

import app.velor.contract.ApiHeaders
import app.velor.contract.auth.ClientPlatform
import app.velor.contract.error.ApiErrorCode
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.AppCheckTokenProvider
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvent
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.BffClient
import app.velor.core.network.BffPublicClient
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.model.ApiError
import app.velor.core.network.util.ApiHandlerUtils
import app.velor.core.testing.BaseTest
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class BffPluginAppCheckTest : BaseTest() {

    private val handlerUtils = ApiHandlerUtils(object : NetworkProvider {
        override val internetIsConnected = true
    })

    @Test
    fun `GIVEN an App Check token WHEN calling through both clients THEN both send it`() = runTest {
        val setup = Setup { ok() }

        setup.publicHttp.get(PATH)
        setup.securedHttp.get(PATH)

        assertEquals(listOf(listOf("check-1"), listOf("check-1")), setup.appCheckHeaders())
        assertEquals(listOf(null, "Bearer id-old"), setup.authorizations())
    }

    @Test
    fun `GIVEN no App Check token WHEN calling through both clients THEN neither sends the header`() = runTest {
        val setup = Setup(FakeAppCheck(cached = null)) { ok() }

        setup.publicHttp.get(PATH)
        setup.securedHttp.get(PATH)

        assertEquals(listOf(null, null), setup.appCheckHeaders())
    }

    @Test
    fun `GIVEN a rejected token WHEN calling the public client THEN it retries with a single new header`() = runTest {
        val appCheck = FakeAppCheck()
        val setup = Setup(appCheck) { attempt -> if (attempt == 1) appCheckFailure() else ok() }

        setup.publicHttp.get(PATH)

        assertEquals(listOf(listOf("check-1"), listOf("check-2")), setup.appCheckHeaders())
        assertEquals(listOf(false, true), appCheck.refreshes)
    }

    @Test
    fun `GIVEN a second App Check failure WHEN calling THEN it does not retry again nor end the session`() = runTest {
        val setup = Setup { appCheckFailure() }
        val events = eventsOf(setup)

        val failure = assertFailsWith<ApiError.Server> {
            handlerUtils.errorHandler { setup.securedHttp.get(PATH) }
        }

        assertEquals(ApiErrorCode.APP_CHECK_FAILED, failure.code)
        assertEquals(2, setup.requests.size)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN no new token WHEN the App Check fails THEN the original response is returned`() = runTest {
        val setup = Setup(FakeAppCheck(renewed = null)) { appCheckFailure() }

        val failure = assertFailsWith<ApiError.Server> {
            handlerUtils.errorHandler { setup.publicHttp.get(PATH) }
        }

        assertEquals(ApiErrorCode.APP_CHECK_FAILED, failure.code)
        assertEquals(1, setup.requests.size)
    }

    @Test
    fun `GIVEN an App Check failure then an expired ID token WHEN calling THEN both are renewed`() = runTest {
        val setup = Setup { attempt ->
            when (attempt) {
                1 -> appCheckFailure()
                2 -> failure(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED")
                else -> ok()
            }
        }
        val events = eventsOf(setup)

        setup.securedHttp.get(PATH)

        assertEquals(listOf(listOf("check-1"), listOf("check-2"), listOf("check-2")), setup.appCheckHeaders())
        assertEquals(listOf("Bearer id-old", "Bearer id-old", "Bearer id-new"), setup.authorizations())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `GIVEN an expired ID token then an App Check failure WHEN calling THEN both are renewed`() = runTest {
        val setup = Setup { attempt ->
            when (attempt) {
                1 -> failure(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED")
                2 -> appCheckFailure()
                else -> ok()
            }
        }

        setup.securedHttp.get(PATH)

        assertEquals(listOf(listOf("check-1"), listOf("check-1"), listOf("check-2")), setup.appCheckHeaders())
        assertEquals(listOf("Bearer id-old", "Bearer id-new", "Bearer id-new"), setup.authorizations())
    }

    @Test
    fun `GIVEN another 403 WHEN calling THEN it is not retried and the code reaches the caller`() = runTest {
        val setup = Setup { failure(HttpStatusCode.Forbidden, "EMAIL_NOT_VERIFIED") }

        val failure = assertFailsWith<ApiError.Server> {
            handlerUtils.errorHandler { setup.publicHttp.get(PATH) }
        }

        assertEquals(ApiErrorCode.EMAIL_NOT_VERIFIED, failure.code)
        assertEquals(1, setup.requests.size)
    }

    @Test
    fun `GIVEN a provider that fails WHEN calling THEN the request goes without the header`() = runTest {
        listOf(IllegalStateException("unavailable"), CancellationException("inner")).forEach { error ->
            val setup = Setup(FailingAppCheck(error)) { ok() }

            setup.publicHttp.get(PATH)

            assertNull(setup.requests.single().headers[ApiHeaders.APP_CHECK])
        }
    }

    @Test
    fun `GIVEN a provider that takes too long WHEN calling THEN the request goes without the header`() = runTest {
        val sent = mutableListOf<HttpRequestData>()
        val engine = MockEngine { request ->
            sent += request
            ok()
        }
        val client = HttpClient(engine) {
            install(BffPlugin) {
                endpointRepository = Endpoint
                clientPlatform = requireNotNull(ClientPlatform.fromHeader("android"))
                appCheckTokenProvider = StuckAppCheck()
                appCheckTimeout = 50.milliseconds
            }
        }

        client.get(PATH)

        assertNull(sent.single().headers[ApiHeaders.APP_CHECK])
    }

    @Test
    fun `GIVEN a pending token WHEN the caller is cancelled THEN nothing is sent`() = runTest {
        val appCheck = StuckAppCheck()
        val setup = Setup(appCheck) { ok() }
        val call = launch { setup.publicHttp.get(PATH) }
        appCheck.reached.await()

        call.cancelAndJoin()

        assertTrue(setup.requests.isEmpty())
    }

    private fun TestScope.eventsOf(setup: Setup): List<SessionEvent> {
        val received = mutableListOf<SessionEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            setup.events.events.collect { received += it }
        }
        return received
    }

    private fun MockRequestHandleScope.ok() = respond("{}", HttpStatusCode.OK, JSON_HEADERS)

    private fun MockRequestHandleScope.failure(status: HttpStatusCode, code: String) =
        respond("""{"code":"$code","message":"m","requestId":"r"}""", status, JSON_HEADERS)

    private fun MockRequestHandleScope.appCheckFailure() = failure(HttpStatusCode.Forbidden, "APP_CHECK_FAILED")

    private class Setup(
        appCheck: AppCheckTokenProvider = FakeAppCheck(),
        handler: MockRequestHandleScope.(attempt: Int) -> HttpResponseData,
    ) {
        val requests = mutableListOf<HttpRequestData>()
        val events = SessionEvents()
        private val engine = MockEngine { request ->
            requests += request
            handler(requests.size)
        }
        private val builder = object : HttpClientBuilder(Config) {
            override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
        }
        val publicHttp = BffPublicClient(builder, Endpoint, Config, appCheck).http
        val securedHttp = BffClient(builder, Endpoint, Tokens, events, Config, appCheck).http

        fun appCheckHeaders() = requests.map { it.headers.getAll(ApiHeaders.APP_CHECK) }

        fun authorizations() = requests.map { it.headers[HttpHeaders.Authorization] }
    }

    private class FakeAppCheck(
        private val cached: String? = "check-1",
        private val renewed: String? = "check-2",
    ) : AppCheckTokenProvider {
        val refreshes = mutableListOf<Boolean>()

        override suspend fun getToken(forceRefresh: Boolean): String? {
            refreshes += forceRefresh
            return if (forceRefresh) renewed else cached
        }
    }

    private class FailingAppCheck(private val error: Exception) : AppCheckTokenProvider {
        override suspend fun getToken(forceRefresh: Boolean): String? = throw error
    }

    private class StuckAppCheck : AppCheckTokenProvider {
        val reached = CompletableDeferred<Unit>()

        override suspend fun getToken(forceRefresh: Boolean): String? {
            reached.complete(Unit)
            awaitCancellation()
        }
    }

    private object Tokens : AuthTokenProvider {
        override suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String?) =
            if (forceRefresh) "id-new" else "id-old"
    }

    private object Endpoint : BffEndpointRepository {
        override val isOverrideAllowed = false
        override val baseUrl: Flow<String> = flowOf("http://bff.test")
        override suspend fun getBaseUrl() = "http://bff.test"
        override suspend fun getOverride(): String? = null
        override suspend fun setOverride(url: String): BffOverrideResult = BffOverrideResult.NotAllowed
        override suspend fun clearOverride() = Unit
    }

    private object Config : BuildConfigProvider {
        override val buildConfig =
            BuildConfigModel("app.velor.test", "1", 1, BuildType.RELEASE, Flavor.DEVELOP, "android", "1")
    }

    private companion object {
        const val PATH = "/v1/me"
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
