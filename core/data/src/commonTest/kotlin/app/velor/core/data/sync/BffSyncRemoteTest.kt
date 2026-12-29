package app.velor.core.data.sync

import app.velor.contract.ApiHeaders
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.common.provider.NetworkProvider
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.sync.PreferenceChange
import app.velor.core.domain.finance.sync.SyncChange
import app.velor.core.domain.finance.sync.SyncItemStatus
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.SyncPush
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import app.velor.core.domain.finance.usecase.SyncNowUseCase
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.AuthTokenProvider
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.provider.NoAppCheckTokenProvider
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.session.SessionEvents
import app.velor.core.network.BffClient
import app.velor.core.network.HttpClientBuilder
import app.velor.core.network.util.ApiCallUtils
import app.velor.core.network.util.ApiHandlerUtils
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakePrincipalCurrencySync
import app.velor.core.testing.finance.FakeSyncLocalStore
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.content.TextContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class BffSyncRemoteTest {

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
            BuildConfigModel("1", 1, BuildType.RELEASE, Flavor.DEVELOP, "android", "1")
    }

    private object Token : AuthTokenProvider {
        override suspend fun getIdToken(forceRefresh: Boolean, rejectedToken: String?) = "id-token"
    }

    private class Setup(
        private val online: Boolean = true,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) {
        val requests = mutableListOf<HttpRequestData>()
        val sessionEvents = SessionEvents()
        private val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        private val builder = object : HttpClientBuilder(Config) {
            override fun createClient(config: HttpClientConfig<*>.() -> Unit) = HttpClient(engine) { config() }
        }
        private val dispatchers = object : DispatcherProvider {
            override val io: CoroutineDispatcher = Dispatchers.Unconfined
            override val default: CoroutineDispatcher = Dispatchers.Unconfined
        }
        val remote = BffSyncRemote(
            client = BffClient(builder, Endpoint, Token, sessionEvents, Config, NoAppCheckTokenProvider),
            apiCallUtils = ApiCallUtils(dispatchers),
            apiHandlerUtils = ApiHandlerUtils(object : NetworkProvider {
                override val internetIsConnected = online
            }),
        )
    }

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
        content = body,
        status = status,
        headers = headersOf(HttpHeaders.ContentType to listOf("application/json")),
    )

    private fun MockRequestHandleScope.error(
        status: HttpStatusCode,
        code: String,
        vararg headers: Pair<String, String>,
    ) = respond(
        content = """{"code":"$code","message":"x"}""",
        status = status,
        headers = headersOf(
            HttpHeaders.ContentType to listOf("application/json"),
            *headers.map { it.first to listOf(it.second) }.toTypedArray(),
        ),
    )

    private fun at(millis: Long) = Instant.fromEpochMilliseconds(millis)

    private val category = Category("c1", "Mercado", "MER", CategoryFlow.EXPENSE, null, at(10), at(20), "groceries")

    private val account = FinancialAccount(
        id = "a1", name = "Conta", sigla = "CON", kind = AccountKind.CHECKING, currency = "BRL",
        openingBalanceCents = -500, openingDate = LocalDate(2026, 1, 1), settleInstallmentsFrom = LocalDate(2026, 2, 1),
        statementClosingDay = 5, institutionIspb = "18236120", archivedAt = at(99), createdAt = at(1),
        updatedAt = at(2),
    )

    private val transaction = FinancialTransaction(
        id = "t1", type = TransactionType.EXPENSE, amountCents = -1250, date = LocalDate(2026, 6, 10),
        settled = true, accountId = "a1", categoryId = "c1", description = "Feira",
        seriesId = "s1", occurrenceMonth = YearMonth(2026, 6), createdAt = at(5), updatedAt = at(6),
    )

    private fun body(request: HttpRequestData) =
        Json.parseToJsonElement((request.body as TextContent).text).jsonObject

    private val pushAnswer = """{"results":[
        {"entity":"CATEGORY","id":"c1","status":"ACCEPTED","version":41},
        {"entity":"ACCOUNT","id":"a1","status":"IGNORED","version":7,"reason":"DELETED"},
        {"entity":"TRANSACTION","id":"t1","status":"INVALID","errors":[{"field":"amountCents","code":"TOO_LARGE"}]},
        {"entity":"PREFERENCES","status":"ACCEPTED","version":3}
    ]}"""

    @Test
    fun `push sends the key and the bearer to the push route with the rows as text and numbers`() = runTest {
        val setup = Setup { json(pushAnswer) }
        val batch = SyncPush(
            categories = listOf(SyncChange(category, null, baseVersion = null, generated = true)),
            accounts = listOf(SyncChange(account, at(77), baseVersion = 6, generated = false)),
            transactions = listOf(SyncChange(transaction, null, baseVersion = 2, generated = false)),
            preferences = PreferenceChange("USD", at(33), baseVersion = 1),
        )

        setup.remote.push(batch, "key-1")

        val request = setup.requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/v1/sync/push", request.url.encodedPath)
        assertEquals("key-1", request.headers[ApiHeaders.IDEMPOTENCY_KEY])
        assertEquals("Bearer id-token", request.headers[HttpHeaders.Authorization])
        val sent = body(request)
        assertEquals(2, sent.getValue("schemaVersion").jsonPrimitive.int)
        val sentCategory = sent.getValue("categories").jsonArray.single().jsonObject
        assertEquals("EXPENSE", sentCategory.getValue("flow").jsonPrimitive.content)
        assertEquals("groceries", sentCategory.getValue("icon").jsonPrimitive.content)
        assertEquals(10L, sentCategory.getValue("createdAt").jsonPrimitive.long)
        assertEquals(true, sentCategory.getValue("generated").jsonPrimitive.boolean)
        assertNull(sentCategory["baseVersion"]?.takeIf { it !is kotlinx.serialization.json.JsonNull })
        val sentAccount = sent.getValue("accounts").jsonArray.single().jsonObject
        assertEquals("CHECKING", sentAccount.getValue("kind").jsonPrimitive.content)
        assertEquals("2026-01-01", sentAccount.getValue("openingDate").jsonPrimitive.content)
        assertEquals("2026-02-01", sentAccount.getValue("settleInstallmentsFrom").jsonPrimitive.content)
        assertEquals(-500L, sentAccount.getValue("openingBalanceCents").jsonPrimitive.long)
        assertEquals(77L, sentAccount.getValue("deletedAt").jsonPrimitive.long)
        assertEquals(6L, sentAccount.getValue("baseVersion").jsonPrimitive.long)
        val sentTransaction = sent.getValue("transactions").jsonArray.single().jsonObject
        assertEquals("EXPENSE", sentTransaction.getValue("type").jsonPrimitive.content)
        assertEquals("2026-06", sentTransaction.getValue("occurrenceMonth").jsonPrimitive.content)
        assertEquals("2026-06-10", sentTransaction.getValue("date").jsonPrimitive.content)
        assertEquals(-1250L, sentTransaction.getValue("amountCents").jsonPrimitive.long)
        assertEquals(true, sentTransaction.getValue("settled").jsonPrimitive.boolean)
        val preferences = sent.getValue("preferences").jsonObject
        assertEquals("USD", preferences.getValue("principalCurrency").jsonPrimitive.content)
        assertEquals(33L, preferences.getValue("updatedAt").jsonPrimitive.long)
    }

    @Test
    fun `push sends the pull cursor and reads the next one`() = runTest {
        val setup = Setup { json("""{"results":[],"nextCursor":"c2"}""") }

        val answer = setup.remote.push(SyncPush(pullCursor = "c1"), "key-1")

        assertEquals("c1", body(setup.requests.single()).getValue("pullCursor").jsonPrimitive.content)
        assertEquals("c2", answer.nextCursor)
    }

    @Test
    fun `push maps every result with its table status version reason and refused fields`() = runTest {
        val setup = Setup { json(pushAnswer) }

        val results = setup.remote.push(SyncPush(), "key-1").results

        assertEquals(
            listOf(SyncTable.CATEGORY, SyncTable.ACCOUNT, SyncTable.TRANSACTION, SyncTable.PREFERENCES),
            results.map { it.table },
        )
        assertEquals(listOf("c1", "a1", "t1", null), results.map { it.id })
        assertEquals(
            listOf(SyncItemStatus.ACCEPTED, SyncItemStatus.IGNORED, SyncItemStatus.INVALID, SyncItemStatus.ACCEPTED),
            results.map { it.status },
        )
        assertEquals(listOf(41L, 7L, null, 3L), results.map { it.version })
        assertEquals(app.velor.core.domain.finance.sync.SyncIgnoreReason.DELETED, results[1].reason)
        assertEquals("amountCents:TOO_LARGE", results[2].problems.single().let { it.field + ":" + it.code })
    }

    @Test
    fun `a result the app does not know asks for an update`() = runTest {
        val setup = Setup { json("""{"results":[{"entity":"BUDGET","id":"b","status":"ACCEPTED","version":1}]}""") }

        assertFailsWith<SyncRemoteException.UpdateRequired> { setup.remote.push(SyncPush(), "key-1") }
    }

    private val pullPage = """{
        "categories":[{"id":"c1","name":"Mercado","sigla":"MER","flow":"EXPENSE","createdAt":10,"updatedAt":20,
            "deletedAt":null,"version":41}],
        "accounts":[{"id":"a1","name":"Conta","sigla":"CON","kind":"CHECKING","currency":"BRL",
            "openingBalanceCents":-500,"openingDate":"2026-01-01","includeInTotal":true,"createdAt":1,
            "updatedAt":2,"deletedAt":9,            "version":42}],
        "series":[],
        "transactions":[{"id":"t1","type":"EXPENSE","amountCents":-1250,"date":"2026-06-10","settled":true,"accountId":"a1",
            "currency":"BRL","description":"Feira","excludedFromTotals":false,"occurrenceMonth":"2026-06",
            "seriesId":"s1","autoSettle":true,"onNextStatement":false,"createdAt":5,"updatedAt":6,
            "version":43}],
        "preferences":{"principalCurrency":"USD","updatedAt":33,"version":4},
        "nextCursor":"c-2","hasMore":true}"""

    @Test
    fun `push sends tags and the tag ids of entries and series`() = runTest {
        val setup = Setup { json(pushAnswer) }
        val batch = SyncPush(
            tags = listOf(SyncChange(Tag("g1", "Viagem", at(3), at(4)), at(8), baseVersion = 5, generated = false)),
            transactions = listOf(
                SyncChange(transaction.copy(tagIds = listOf("g1", "g2")), null, baseVersion = null, generated = false),
            ),
        )

        setup.remote.push(batch, "key-1")

        val sent = body(setup.requests.single())
        val sentTag = sent.getValue("tags").jsonArray.single().jsonObject
        assertEquals("Viagem", sentTag.getValue("name").jsonPrimitive.content)
        assertEquals(3L, sentTag.getValue("createdAt").jsonPrimitive.long)
        assertEquals(8L, sentTag.getValue("deletedAt").jsonPrimitive.long)
        assertEquals(5L, sentTag.getValue("baseVersion").jsonPrimitive.long)
        val sentTransaction = sent.getValue("transactions").jsonArray.single().jsonObject
        assertEquals(
            listOf("g1", "g2"),
            sentTransaction.getValue("tagIds").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `pull reads tags and the tag ids of entries`() = runTest {
        val setup = Setup {
            json(
                """{"categories":[],"accounts":[],"series":[],
                "tags":[{"id":"g1","name":"Viagem","createdAt":3,"updatedAt":4,"deletedAt":null,"version":9}],
                "transactions":[{"id":"t1","type":"EXPENSE","amountCents":-10,"date":"2026-06-10","settled":true,
                "accountId":"a1","categoryId":"c1","tagIds":["g1"],"currency":"BRL","description":"",
                "excludedFromTotals":false,"autoSettle":true,"onNextStatement":false,"createdAt":5,"updatedAt":6,
                "deletedAt":null,"version":10}],
                "nextCursor":"c-2","hasMore":false}""",
            )
        }

        val page = setup.remote.pull(null, 500)

        val tag = page.tags.single()
        assertEquals("Viagem", tag.value.name)
        assertEquals(at(4), tag.value.updatedAt)
        assertEquals(9L, tag.version)
        assertEquals(listOf("g1"), page.transactions.single().value.tagIds)
    }

    @Test
    fun `pull asks for the cursor and the limit and keeps every row exactly as the server sent it`() = runTest {
        val setup = Setup { json(pullPage) }

        val page = setup.remote.pull("c-1", 500)

        val request = setup.requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("/v1/sync/pull", request.url.encodedPath)
        assertEquals("c-1", request.url.parameters["cursor"])
        assertEquals("500", request.url.parameters["limit"])
        assertEquals("c-2", page.nextCursor)
        assertTrue(page.hasMore)
        val category = page.categories.single()
        assertEquals(41L, category.version)
        assertEquals(CategoryFlow.EXPENSE, category.value.flow)
        assertEquals(at(20), category.value.updatedAt)
        assertNull(category.deletedAt)
        val account = page.accounts.single()
        assertEquals(at(9), account.deletedAt)
        assertEquals(LocalDate(2026, 1, 1), account.value.openingDate)
        assertEquals(-500L, account.value.openingBalanceCents)
        val transaction = page.transactions.single().value
        assertEquals(LocalDate(2026, 6, 10), transaction.date)
        assertTrue(transaction.settled)
        assertEquals(YearMonth(2026, 6), transaction.occurrenceMonth)
        assertEquals("Feira", transaction.description)
        assertEquals("USD", page.preferences?.principalCurrency)
        assertEquals(4L, page.preferences?.version)
    }

    @Test
    fun `the first page goes without a cursor and the next one carries the cursor it returned`() = runTest {
        val pages = ArrayDeque(
            listOf(
                """{"nextCursor":"c-1","hasMore":true}""",
                """{"nextCursor":"c-2","hasMore":false}""",
            ),
        )
        val setup = Setup { json(pages.removeFirst()) }

        val first = setup.remote.pull(null, 100)
        val second = setup.remote.pull(first.nextCursor, 100)

        assertNull(setup.requests[0].url.parameters["cursor"])
        assertEquals("c-1", setup.requests[1].url.parameters["cursor"])
        assertEquals("100", setup.requests[1].url.parameters["limit"])
        assertTrue(first.hasMore)
        assertEquals(false, second.hasMore)
    }

    @Test
    fun `a type of a row that this app does not know asks for an update`() = runTest {
        val rows = listOf(
            """"categories":[{"id":"c1","name":"x","sigla":"X","flow":"SAVING","createdAt":1,"updatedAt":1,
            "version":1}]""",
            """"accounts":[{"id":"a1","name":"x","sigla":"X","kind":"PREPAID","currency":"BRL",
            "openingBalanceCents":0,"openingDate":"2026-01-01","includeInTotal":true,"createdAt":1,"updatedAt":1,
            "version":2}]""",
            """"series":[{"id":"s1","kind":"WEEKLY","description":"x","accountId":"a1","categoryId":"c1",
            "excludedFromTotals":false,"amountCents":-1250,"currency":"BRL","startDate":"2026-06-10","dayOfMonth":10,
            "autoSettle":true,"createdAt":1,"updatedAt":2,"version":3}]""",
            """"transactions":[{"id":"t1","type":"REFUND","amountCents":-1250,"date":"2026-06-10","settled":false,
            "accountId":"a1","currency":"BRL","description":"x","excludedFromTotals":false,"autoSettle":true,
            "onNextStatement":false,"createdAt":5,"updatedAt":6,"version":3}]""",
        )

        rows.forEach { row ->
            val setup = Setup { json("""{$row,"nextCursor":"c","hasMore":false}""") }

            assertFailsWith<SyncRemoteException.UpdateRequired> { setup.remote.pull(null, 10) }
        }
    }

    @Test
    fun `a page with a row without the paid mark is not written and does not move the cursor`() = runTest {
        val pages = ArrayDeque(
            listOf(
                """{"nextCursor":"c-1","hasMore":true}""",
                """{"transactions":[{"id":"t1","type":"EXPENSE","amountCents":-1250,"date":"2026-06-10",
                "accountId":"a1","currency":"BRL","description":"x","excludedFromTotals":false,"autoSettle":true,
                "onNextStatement":false,"createdAt":5,"updatedAt":6,"version":3}],
                "nextCursor":"c-2","hasMore":false}""",
            ),
        )
        val setup = Setup { json(pages.removeFirst()) }
        val store = FakeSyncLocalStore("user-1")
        val engine = SyncNowUseCase(
            store, setup.remote, FakePrincipalCurrencySync("user-1"), FakeFinanceClock(now = at(1_000_000)),
            PrefixedIds("device"), { true },
        ) {}

        val outcome = engine()

        assertEquals(SyncOutcome.ServerError, outcome)
        assertEquals("c-1", store.readState().cursor)
        assertTrue(store.transactions.rows.isEmpty())
    }

    @Test
    fun `a malformed date in a row is a server failure`() = runTest {
        val setup = Setup {
            json(
                """{"accounts":[{"id":"a1","name":"x","sigla":"X","kind":"CASH","currency":"BRL",
                "openingBalanceCents":0,"openingDate":"not-a-date","includeInTotal":true,"createdAt":1,"updatedAt":1,
                "version":1}],
                "nextCursor":"c","hasMore":false}""",
            )
        }

        assertFailsWith<SyncRemoteException.ServerFailure> { setup.remote.pull(null, 10) }
    }

    @Test
    fun `401 is an invalid session and still reaches the session events`() = runTest {
        val setup = Setup { error(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") }
        val event = backgroundScope.async(UnconfinedTestDispatcher(testScheduler), CoroutineStart.UNDISPATCHED) {
            setup.sessionEvents.events.first()
        }

        assertFailsWith<SyncRemoteException.InvalidSession> { setup.remote.pull(null, 10) }

        val received = withContext(Dispatchers.Default) { withTimeout(10.seconds) { event.await() } }
        assertEquals("id-token", received.rejectedToken)
    }

    @Test
    fun `403 with EMAIL_NOT_VERIFIED is an e-mail failure and another 403 is a server failure`() = runTest {
        val unverified = Setup { error(HttpStatusCode.Forbidden, "EMAIL_NOT_VERIFIED") }
        val appCheck = Setup { error(HttpStatusCode.Forbidden, "APP_CHECK_FAILED") }

        assertFailsWith<SyncRemoteException.EmailNotVerified> { unverified.remote.pull(null, 10) }
        assertFailsWith<SyncRemoteException.ServerFailure> { appCheck.remote.pull(null, 10) }
    }

    @Test
    fun `426 asks for an update`() = runTest {
        val setup = Setup { error(HttpStatusCode.UpgradeRequired, "APP_UPDATE_REQUIRED") }

        assertFailsWith<SyncRemoteException.UpdateRequired> { setup.remote.push(SyncPush(), "key-1") }
    }

    @Test
    fun `429 carries the Retry-After wait and tolerates its absence`() = runTest {
        val withWait = Setup { error(HttpStatusCode.TooManyRequests, "RATE_LIMITED", HttpHeaders.RetryAfter to "30") }
        val withoutWait = Setup { error(HttpStatusCode.TooManyRequests, "RATE_LIMITED") }

        val limited = assertFailsWith<SyncRemoteException.TooManyRequests> { withWait.remote.pull(null, 10) }
        val unknown = assertFailsWith<SyncRemoteException.TooManyRequests> { withoutWait.remote.pull(null, 10) }

        assertEquals(30.seconds, limited.retryAfter)
        assertNull(unknown.retryAfter)
    }

    @Test
    fun `409 with a reused idempotency key is a key reused failure`() = runTest {
        val setup = Setup { error(HttpStatusCode.Conflict, "IDEMPOTENCY_KEY_REUSED") }

        assertFailsWith<SyncRemoteException.KeyReused> { setup.remote.push(SyncPush(), "key-1") }
    }

    @Test
    fun `503 and other 5xx answers are server failures`() = runTest {
        listOf(
            HttpStatusCode.ServiceUnavailable to "SERVICE_UNAVAILABLE",
            HttpStatusCode.InternalServerError to "INTERNAL",
        )
            .forEach { (status, code) ->
                val setup = Setup { error(status, code) }

                assertFailsWith<SyncRemoteException.ServerFailure> { setup.remote.pull(null, 10) }
            }
    }

    @Test
    fun `a network failure and a timeout without internet are network failures`() = runTest {
        val down = Setup(online = false) { throw IOException("down") }
        val slow = Setup(online = false) { throw HttpRequestTimeoutException("http://bff.test", 20_000) }

        assertIs<SyncRemoteException.Network>(assertFailsWith<SyncRemoteException> { down.remote.pull(null, 10) })
        assertIs<SyncRemoteException.Network>(
            assertFailsWith<SyncRemoteException> { slow.remote.push(SyncPush(), "k") },
        )
    }

    @Test
    fun `a network failure and a timeout with internet are server failures`() = runTest {
        val down = Setup { throw IOException("down") }
        val slow = Setup { throw HttpRequestTimeoutException("http://bff.test", 20_000) }

        assertFailsWith<SyncRemoteException.ServerFailure> { down.remote.pull(null, 10) }
        assertFailsWith<SyncRemoteException.ServerFailure> { slow.remote.push(SyncPush(), "k") }
    }

    @Test
    fun `an unreachable server leaves the synchronization failed`() = runTest {
        val setup = Setup { throw IOException("down") }
        val store = FakeSyncLocalStore("user-1")
        store.categories.save(category)
        val clock = FakeFinanceClock(now = at(1_000_000))
        val engine = SyncNowUseCase(
            store, setup.remote, FakePrincipalCurrencySync("user-1"), clock, PrefixedIds("device"), { true },
        ) {}
        val status = ObserveSyncStatusUseCase(FakeAuth(verifiedUser()), store, engine, clock, flowOf(true))

        val outcome = engine()

        assertEquals(SyncOutcome.ServerError, outcome)
        assertEquals(SyncNowUseCase.CODE_SERVER, store.readState().lastErrorCode)
        assertEquals(SyncPhase.Failed, status.observe().first().phase)
    }

    @Test
    fun `no failure message carries row content`() = runTest {
        val setup = Setup { error(HttpStatusCode.InternalServerError, "INTERNAL") }

        val failure = assertFailsWith<SyncRemoteException.ServerFailure> {
            setup.remote.push(SyncPush(categories = listOf(SyncChange(category, null, null, false))), "k")
        }

        assertTrue("Mercado" !in failure.message.orEmpty())
    }

    @Test
    fun `push sends a yearly series with its kind as text`() = runTest {
        val setup = Setup { json(pushAnswer) }
        val yearly = TransactionSeries(
            id = "s1", kind = SeriesKind.YEARLY, description = "Seguro", accountId = "a1", categoryId = "c1",
            excludedFromTotals = false, amountCents = -1250, installments = null,
            startDate = LocalDate(2026, 6, 10), endDate = null, dayOfMonth = 10, createdAt = at(1), updatedAt = at(2),
        )

        setup.remote.push(
            SyncPush(series = listOf(SyncChange(yearly, null, baseVersion = null, generated = false))),
            "key-1",
        )

        val sent = body(setup.requests.single()).getValue("series").jsonArray.single().jsonObject
        assertEquals("YEARLY", sent.getValue("kind").jsonPrimitive.content)
    }

    @Test
    fun `pull reads a yearly series`() = runTest {
        fun row(id: String, kind: String) = """{"id":"$id","kind":"$kind","description":"x","accountId":"a1",
            "categoryId":"c1","excludedFromTotals":false,"amountCents":-1250,"currency":"BRL",
            "startDate":"2026-06-10","dayOfMonth":10,"autoSettle":true,"createdAt":1,"updatedAt":2,"version":3}"""
        val setup = Setup {
            json(
                """{"categories":[],"accounts":[],"transactions":[],
                "series":[${row("s1", "YEARLY")}],"nextCursor":"c","hasMore":false}""",
            )
        }

        val series = setup.remote.pull(null, 10).series

        assertEquals(SeriesKind.YEARLY, series[0].value.kind)
    }

    @Test
    fun `push always sends how a purchase is paid`() = runTest {
        val setup = Setup { json(pushAnswer) }
        val purchase = TransactionSeries(
            id = "s1", kind = SeriesKind.INSTALLMENT, description = "TV", accountId = "a1", categoryId = "c1",
            amountCents = -1250, installments = 2, startDate = LocalDate(2026, 6, 10), createdAt = at(1),
            updatedAt = at(2),
        )

        setup.remote.push(
            SyncPush(
                series = listOf(purchase, purchase.copy(id = "s2", autoSettle = false))
                    .map { SyncChange(it, null, baseVersion = null, generated = false) },
            ),
            "key-1",
        )

        val sent = body(setup.requests.single()).getValue("series").jsonArray.map { it.jsonObject }
        assertEquals(listOf("true", "false"), sent.map { it.getValue("autoSettle").jsonPrimitive.content })
    }
}
