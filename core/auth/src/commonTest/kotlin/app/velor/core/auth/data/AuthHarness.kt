package app.velor.core.auth.data

import app.velor.contract.auth.AuthSessionResponse
import app.velor.contract.auth.AuthUserDto
import app.velor.core.auth.data.remote.PublicAuthApi
import app.velor.core.auth.data.remote.SecuredAuthApi
import app.velor.core.auth.data.repository.AuthRepositoryImpl
import app.velor.core.auth.usecase.AccountDataCleanup
import app.velor.core.auth.usecase.DeleteUserAccountUseCase
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.domain.provider.NoAppCheckTokenProvider
import app.velor.core.domain.repository.UserDataEraser
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import app.velor.core.auth.data.repository.AccountNoticeRepositoryImpl
import app.velor.core.auth.data.repository.AccountRepositoryImpl
import app.velor.core.auth.data.session.SecureStringStore
import app.velor.core.auth.data.session.SessionManager
import app.velor.core.auth.data.session.SessionStorage
import app.velor.core.auth.data.session.TabSession
import app.velor.core.auth.data.session.TabSharedStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.testing.provider.FakeLegalDocumentsProvider
import app.velor.core.network.BffClient
import app.velor.core.network.BffPublicClient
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.Json

internal class FakeSecureStringStore(override val isPersistent: Boolean = true) : SecureStringStore {
    var value: String? = null
    var gate: CompletableDeferred<Unit>? = null
    val gateReached = CompletableDeferred<Unit>()
    override suspend fun get() = value
    override suspend fun put(value: String) {
        passGate()
        this.value = value
    }

    override suspend fun remove() {
        passGate()
        value = null
    }

    private suspend fun passGate() {
        val current = gate ?: return
        gateReached.complete(Unit)
        current.await()
    }
}

/** The storage shared by the tabs of one browser; [notifyTabs] stands for the storage event. */
internal class FakeTabSharedStore : TabSharedStore {
    val values = mutableMapOf<String, String>()
    private val mutableChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    override val changes = mutableChanges.asSharedFlow()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }

    fun notifyTabs() {
        mutableChanges.tryEmit(Unit)
    }
}

internal class FakeGoogleSignInSupport : GoogleSignInSupport {
    override var isAvailable = true
    var cleared = 0
    var clearFailsWith: Exception? = null
    override suspend fun clearCredentialState() {
        cleared++
        clearFailsWith?.let { throw it }
    }
}

internal class FakeEraser : UserDataEraser {
    val erased = mutableListOf<String>()
    var failWith: Exception? = null
    var onErase: (suspend (String) -> Unit)? = null
    override suspend fun erase(userId: String) {
        onErase?.invoke(userId)
        erased += userId
        failWith?.let { throw it }
    }
}

private object FakeEndpoint : BffEndpointRepository {
    override val isOverrideAllowed = false
    override val baseUrl: Flow<String> = flowOf(BASE_URL)
    override suspend fun getBaseUrl() = BASE_URL
    override suspend fun getOverride(): String? = null
    override suspend fun setOverride(url: String): BffOverrideResult = BffOverrideResult.NotAllowed
    override suspend fun clearOverride() = Unit
}

private const val BASE_URL = "http://bff.test"

private object FakeBuildConfig : BuildConfigProvider {
    override val buildConfig = BuildConfigModel(
        applicationId = "app.velor.test",
        versionName = "1",
        versionCode = 1,
        buildType = BuildType.RELEASE,
        flavor = Flavor.DEVELOP,
        platform = "android",
        osVersion = "1",
    )
}

internal fun jsonResponse(
    scope: MockRequestHandleScope,
    status: HttpStatusCode,
    body: String,
    vararg extra: Pair<String, String>,
) =
    scope.respond(
        content = body,
        status = status,
        headers = headersOf(
            HttpHeaders.ContentType to listOf("application/json"),
            *extra.map { it.first to listOf(it.second) }.toTypedArray(),
        ),
    )

internal fun errorBody(code: String) = """{"code":"$code","message":"m","requestId":"r"}"""

internal fun sessionBody(idToken: String, refreshToken: String) = Json.encodeToString(
    AuthSessionResponse.serializer(),
    sessionResponse(idToken, refreshToken),
)

internal fun sessionBodyFor(userId: String, email: String, idToken: String, refreshToken: String) =
    Json.encodeToString(AuthSessionResponse.serializer(), sessionResponseFor(userId, email, idToken, refreshToken))

internal fun sessionResponse(idToken: String, refreshToken: String) =
    sessionResponseFor("user-1", "ana@email.com", idToken, refreshToken)

internal fun sessionResponseFor(
    userId: String,
    email: String,
    idToken: String,
    refreshToken: String,
    expired: Boolean = false,
) =
    AuthSessionResponse(
        idToken = idToken,
        expiresIn = if (expired) 0 else 3600,
        refreshToken = refreshToken,
        user = AuthUserDto(userId, email, "Ana", true, listOf("password")),
    )

internal const val ME_BODY_WITHOUT_CONSENT =
    """{"userId":"user-1","email":"ana@email.com","displayName":"Ana Lima",""" +
        """"emailVerified":true,"providers":["password"],"createdAt":"2026-01-01T00:00:00Z"}"""

internal val ME_BODY = ME_BODY_WITHOUT_CONSENT.dropLast(1) + ""","consent":{"required":false,"pending":[]}}"""

internal fun HttpRequestData.bearer() = headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")

internal class AuthHarness(
    val noticeStore: FakeSecureStringStore = FakeSecureStringStore(),
    persistentSession: Boolean = true,
    val tabStore: FakeTabSharedStore? = null,
    timeSource: TimeSource = TimeSource.Monotonic,
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
) {
    val requests = mutableListOf<HttpRequestData>()
    val events = SessionEvents()
    var nowMillis = 1_000_000L
    val notices = AccountNoticeRepositoryImpl(noticeStore) { nowMillis }
    private val engine = MockEngine { request ->
        requests += request
        handler(request)
    }
    private val builder = object : HttpClientBuilder(FakeBuildConfig) {
        override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
    }
    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val default: CoroutineDispatcher = Dispatchers.Unconfined
    }
    private val callUtils = ApiCallUtils(dispatchers)
    private val handlerUtils = ApiHandlerUtils(object : NetworkProvider {
        override val internetIsConnected = true
    })
    val store = FakeSecureStringStore(persistentSession)
    private val publicClient = BffPublicClient(builder, FakeEndpoint, FakeBuildConfig, NoAppCheckTokenProvider)
    private val publicApi = PublicAuthApi(publicClient, callUtils, handlerUtils)
    val session = SessionManager(publicApi, SessionStorage(store), notices, tabStore?.let(::TabSession), timeSource)
    private val client =
        BffClient(builder, FakeEndpoint, session, events, FakeBuildConfig, NoAppCheckTokenProvider)
    val accounts = AccountRepositoryImpl(client, callUtils, handlerUtils, session, notices)
    val googleSupport = FakeGoogleSignInSupport()
    val auth = AuthRepositoryImpl(
        publicApi,
        SecuredAuthApi(client, callUtils, handlerUtils),
        session,
        notices,
        googleSupport,
        FakeLegalDocumentsProvider(),
    )
    val eraser = FakeEraser()
    val cleanup = AccountDataCleanup(eraser, notices)
    val deleteAccount = DeleteUserAccountUseCase(accounts, auth, eraser, notices)

    fun listenToSession(): CoroutineScope {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        events.events.onEach { session.invalidateRejected(it.rejectedToken) }.launchIn(scope)
        return scope
    }

    suspend fun awaitRefusal() {
        val userId = withContext(Dispatchers.Default) { withTimeout(5.seconds) { session.refusedUsers.receive() } }
        cleanup.onSessionRefused(userId)
    }

    suspend fun settleGone() {
        while (true) {
            val userId = session.goneUsers.tryReceive().getOrNull() ?: break
            cleanup.eraseAll(userId)
        }
    }

    fun requestsTo(path: String) = requests.filter { it.url.encodedPath == path }
}
