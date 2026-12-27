package app.velor.core.data.repository

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import app.velor.contract.institution.InstitutionDto
import app.velor.contract.institution.InstitutionsResponse
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.data.datasource.PreferenceDataSource
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.provider.NoAppCheckTokenProvider
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.BffClient
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class InstitutionRepositoryImplTest {

    private class MemoryPreferences : PreferenceDataSource {
        val state = MutableStateFlow(preferencesOf())
        var failWrites = false
        var failReads = false
        override suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
            if (failWrites) throw IOException("disk full")
            state.update { current -> current.toMutablePreferences().also { it[key] = value } }
        }

        override suspend fun <T> update(block: (MutablePreferences) -> T): T {
            val edited = state.value.toMutablePreferences()
            val result = block(edited)
            state.value = edited
            return result
        }

        override fun <T> getData(onGetValue: (Preferences) -> T) = state.map {
            if (failReads) throw IOException("disk unreadable")
            onGetValue(it)
        }
    }

    @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
    private class FakeAuth(signedIn: Boolean) : AuthRepository {
        private val state = MutableStateFlow<AuthState>(
            if (signedIn) {
                AuthState.SignedIn(
                    app.velor.core.domain.model.auth.AuthUser("user-1", "ana@email.com", "Ana", true, emptyList()),
                )
            } else {
                AuthState.SignedOut
            },
        )
        val handled = Channel<Unit>(Channel.UNLIMITED)

        override val authState: StateFlow<AuthState> = object : StateFlow<AuthState> by state {
            override suspend fun collect(collector: FlowCollector<AuthState>): Nothing =
                state.collect(
                    FlowCollector { value ->
                        collector.emit(value)
                        handled.trySend(Unit)
                    },
                )
        }

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit
        override suspend fun signUp(displayName: String, email: String, password: String) = Unit
        override suspend fun resendVerification() = Unit
        override suspend fun refreshEmailVerified() = true
        override suspend fun sendPasswordReset(email: String) = Unit
        override suspend fun signOut() = Unit
        override suspend fun invalidateSession() = Unit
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

    private object Token : AuthTokenProvider {
        override suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String?) = "id-token"
    }

    private class Setup(
        val preferences: MemoryPreferences = MemoryPreferences(),
        signedIn: Boolean = true,
        keepsDataOnDevice: Boolean = true,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) {
        val requests = mutableListOf<HttpRequestData>()
        private val auth = FakeAuth(signedIn)
        private val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        private val builder = object : HttpClientBuilder(Config) {
            override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
        }
        private val dispatchers = object : DispatcherProvider {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val repository = InstitutionRepositoryImpl(
            client = BffClient(builder, Endpoint, Token, SessionEvents(), Config, NoAppCheckTokenProvider),
            apiCallUtils = ApiCallUtils(dispatchers),
            apiHandlerUtils = ApiHandlerUtils(object : NetworkProvider {
                override val internetIsConnected = true
            }),
            preferences = preferences,
            auth = auth,
            dispatchers = dispatchers,
            keepsDataOnDevice = keepsDataOnDevice,
        )

        suspend fun awaitRevalidation() {
            withContext(Dispatchers.Default) { withTimeout(5.seconds) { auth.handled.receive() } }
        }
    }

    private suspend fun seedCopy(preferences: MemoryPreferences) {
        val seed = Setup(preferences) { ok(response("v1", nubank)) }
        seed.repository.observeCatalog().test {
            awaitItem()
            awaitItem()
            seed.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun institution(ispb: String, name: String, code: String? = null, logo: String? = null) =
        InstitutionDto(ispb, code, name, "$name S.A.", logo)

    private fun response(version: String, vararg items: InstitutionDto) =
        InstitutionsResponse(version, items.toList())

    private fun MockRequestHandleScope.ok(body: InstitutionsResponse) = respond(
        content = Json.encodeToString(InstitutionsResponse.serializer(), body),
        status = HttpStatusCode.OK,
        headers = headersOf(
            HttpHeaders.ContentType to listOf("application/json"),
            HttpHeaders.ETag to listOf("\"${body.version}\""),
        ),
    )

    private fun MockRequestHandleScope.status(code: HttpStatusCode, body: String = "") = respond(
        content = body,
        status = code,
        headers = headersOf(HttpHeaders.ContentType to listOf("application/json")),
    )

    private val nubank = institution("18236120", "Nubank", code = "260", logo = "https://logos.test/nu.png")
    private val itau = institution("60701190", "Itaú", code = "341")

    @Test
    fun `mapping reads the code as a number and keeps only https logos and named entries`() {
        val catalog = response(
            "v1",
            nubank,
            institution("00000001", "Banco Antigo", logo = "http://logos.test/old.png"),
            institution("00000002", "Sem Codigo", code = "abc"),
            institution("00000003", " "),
            institution(" ", "Sem Ispb"),
        ).toCatalog()

        val items = assertIs<InstitutionCatalog.Available>(catalog).institutions
        assertEquals(listOf("18236120", "00000001", "00000002"), items.map { it.ispb })
        assertEquals(260, items[0].code)
        assertEquals("https://logos.test/nu.png", items[0].logoUrl)
        assertNull(items[1].logoUrl)
        assertNull(items[2].code)
        assertEquals(InstitutionCatalog.Unavailable, response("v1").toCatalog())
    }

    @Test
    fun `a 200 without a copy is fetched with the bearer and no condition and kept for later`() = runTest {
        val setup = Setup { ok(response("v1", nubank, itau)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            val available = assertIs<InstitutionCatalog.Available>(awaitItem())
            assertEquals(listOf("18236120", "60701190"), available.institutions.map { it.ispb })
            setup.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }

        val request = setup.requests.single()
        assertEquals("/v1/institutions", request.url.encodedPath)
        assertEquals("Bearer id-token", request.headers[HttpHeaders.Authorization])
        assertNull(request.headers[HttpHeaders.IfNoneMatch])
        assertTrue(setup.preferences.state.value.asMap().values.single().toString().contains("\"v1\""))
    }

    @Test
    fun `without data on the device the catalog arrives and nothing is written over the settings`() = runTest {
        val theme = stringPreferencesKey("app_theme")
        val preferences = MemoryPreferences().apply { setData(theme, "DARK") }
        val before = preferences.state.value
        val setup = Setup(preferences, keepsDataOnDevice = false) { ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            assertEquals(1, assertIs<InstitutionCatalog.Available>(awaitItem()).institutions.size)
            setup.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(before, preferences.state.value)
    }

    @Test
    fun `a 304 keeps the copy and sends the version with quotes`() = runTest {
        val preferences = MemoryPreferences()
        seedCopy(preferences)
        val before = preferences.state.value
        val setup = Setup(preferences) { status(HttpStatusCode.NotModified) }

        setup.repository.observeCatalog().test {
            val available = assertIs<InstitutionCatalog.Available>(awaitItem())
            assertEquals(listOf("18236120"), available.institutions.map { it.ispb })
            setup.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals("\"v1\"", setup.requests.single().headers[HttpHeaders.IfNoneMatch])
        assertEquals(before, preferences.state.value)
    }

    @Test
    fun `a newer version replaces the copy`() = runTest {
        val preferences = MemoryPreferences()
        seedCopy(preferences)

        val upgrade = Setup(preferences) { ok(response("v2", nubank, itau)) }
        upgrade.repository.observeCatalog().test {
            assertEquals(1, assertIs<InstitutionCatalog.Available>(awaitItem()).institutions.size)
            assertEquals(2, assertIs<InstitutionCatalog.Available>(awaitItem()).institutions.size)
            upgrade.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }

        val reopened = Setup(preferences) { status(HttpStatusCode.NotModified) }.repository
        assertEquals(2, assertIs<InstitutionCatalog.Available>(reopened.observeCatalog().first()).institutions.size)
    }

    @Test
    fun `the copy works with no network and after reopening`() = runTest {
        val preferences = MemoryPreferences()
        seedCopy(preferences)

        val offline = Setup(preferences) { throw IOException("offline") }

        val catalog = offline.repository.observeCatalog().first()
        assertEquals(listOf("18236120"), assertIs<InstitutionCatalog.Available>(catalog).institutions.map { it.ispb })
    }

    @Test
    fun `a failure with a copy keeps the copy`() = runTest {
        val preferences = MemoryPreferences()
        seedCopy(preferences)
        val failing = Setup(preferences) { status(HttpStatusCode.InternalServerError, """{"code":"INTERNAL"}""") }

        failing.repository.observeCatalog().test {
            assertIs<InstitutionCatalog.Available>(awaitItem())
            failing.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(1, failing.requests.size)
    }

    @Test
    fun `a failure without a copy leaves the catalog unavailable and a later try can still succeed`() = runTest {
        var failing = true
        val setup = Setup {
            if (failing) status(HttpStatusCode.ServiceUnavailable, """{"code":"SERVICE_UNAVAILABLE"}""")
            else ok(response("v1", nubank))
        }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            setup.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        failing = false
        setup.repository.observeCatalog().test {
            assertIs<InstitutionCatalog.Unavailable>(awaitItem())
            assertIs<InstitutionCatalog.Available>(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a network error without a copy leaves the catalog unavailable`() = runTest {
        val setup = Setup { throw IOException("offline") }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            setup.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an unreadable copy is ignored and replaced`() = runTest {
        val preferences = MemoryPreferences()
        preferences.setData(androidx.datastore.preferences.core.stringPreferencesKey("institutions_cache"), "{broken")
        val setup = Setup(preferences) { ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            assertIs<InstitutionCatalog.Available>(awaitItem())
            setup.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }

        assertNull(setup.requests.single().headers[HttpHeaders.IfNoneMatch])
    }

    @Test
    fun `without a session nothing is requested`() = runTest {
        val setup = Setup(signedIn = false) { ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            setup.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        assertTrue(setup.requests.isEmpty())
    }

    @Test
    fun `a second subscription emits at once while the first revalidation is still waiting`() = runTest {
        val release = CompletableDeferred<Unit>()
        val setup = Setup { release.await(); ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            setup.repository.observeCatalog().test {
                assertEquals(InstitutionCatalog.Unavailable, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            release.complete(Unit)
            assertIs<InstitutionCatalog.Available>(awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the accounts list and the account detail emit while the bank request is held`() = runTest {
        val release = CompletableDeferred<Unit>()
        val setup = Setup { release.await(); ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())

            combine(flowOf("ledger"), setup.repository.observeCatalog()) { ledger, catalog -> ledger to catalog }.test {
                assertEquals("ledger" to InstitutionCatalog.Unavailable, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            combine(flowOf("ledger"), flowOf("series"), setup.repository.observeCatalog()) { ledger, _, catalog ->
                ledger to catalog
            }.test {
                assertEquals("ledger" to InstitutionCatalog.Unavailable, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            release.complete(Unit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failure to save the copy still shows the downloaded list`() = runTest {
        val preferences = MemoryPreferences().apply { failWrites = true }
        val setup = Setup(preferences) { ok(response("v1", nubank, itau)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            assertEquals(2, assertIs<InstitutionCatalog.Available>(awaitItem()).institutions.size)
            setup.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failure to read the copy is the same as having no copy`() = runTest {
        val preferences = MemoryPreferences().apply { failReads = true }
        val setup = Setup(preferences) { ok(response("v1", nubank)) }

        setup.repository.observeCatalog().test {
            assertEquals(InstitutionCatalog.Unavailable, awaitItem())
            assertIs<InstitutionCatalog.Available>(awaitItem())
            setup.awaitRevalidation()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a network error with a copy never fails the flow`() = runTest {
        val preferences = MemoryPreferences()
        seedCopy(preferences)
        val offline = Setup(preferences) { throw IOException("offline") }

        offline.repository.observeCatalog().test {
            assertIs<InstitutionCatalog.Available>(awaitItem())
            offline.awaitRevalidation()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(1, offline.requests.size)
    }
}
