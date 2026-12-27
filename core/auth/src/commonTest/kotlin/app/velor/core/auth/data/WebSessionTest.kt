package app.velor.core.auth.data

import app.velor.core.auth.data.session.SessionApplicationRunner
import app.velor.core.auth.data.session.UnsentChanges
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.model.auth.AuthState
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlinx.io.IOException
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val REFRESH = "/v1/auth/refresh"
private const val SIGN_OUT = "/v1/auth/sign-out"
private const val ME = "/v1/me"
private const val PENDING_MARK = "velor_sign_out_pending"
private const val LOGIN_ID = "velor_login"

/** A BFF whose answers the test changes while running. */
private class FakeBff {
    var refresh: WebAnswer = WebAnswer.ok(sessionBody("id-a", "refresh-a"))
    var signOut: WebAnswer = WebAnswer(HttpStatusCode.NoContent, "")
    /** What the renewal answers after its first call. */
    var refreshNext: WebAnswer? = null
    var me: (HttpRequestData) -> WebAnswer = { WebAnswer.ok(ME_BODY) }

    suspend fun handle(scope: MockRequestHandleScope, request: HttpRequestData): HttpResponseData {
        val reply = when (request.url.encodedPath) {
            REFRESH -> refresh.also { refreshNext?.let { next -> refresh = next } }
            SIGN_OUT -> signOut
            else -> me(request)
        }
        reply.gate?.let { gate ->
            reply.reached.complete(Unit)
            gate.await()
        }
        if (reply.status == null) throw IOException("offline")
        return jsonResponse(scope, reply.status, reply.body, *reply.headers)
    }
}

private class WebAnswer(
    val status: HttpStatusCode?,
    val body: String = "",
    val headers: Array<Pair<String, String>> = emptyArray(),
    val gate: CompletableDeferred<Unit>? = null,
) {
    val reached = CompletableDeferred<Unit>()

    companion object {
        fun ok(body: String) = WebAnswer(HttpStatusCode.OK, body)
        fun offline() = WebAnswer(null)
        fun unavailable() = WebAnswer(HttpStatusCode.ServiceUnavailable, errorBody("SERVICE_UNAVAILABLE"))
        fun refused() = WebAnswer(HttpStatusCode.Unauthorized, errorBody("INVALID_REFRESH_TOKEN"))
        fun unauthenticated() = WebAnswer(HttpStatusCode.Unauthorized, errorBody("UNAUTHENTICATED"))
        fun limited(seconds: Int) = WebAnswer(
            HttpStatusCode.TooManyRequests,
            errorBody("TOO_MANY_REQUESTS"),
            arrayOf("Retry-After" to seconds.toString()),
        )
    }
}

private fun otherUser() = sessionBodyFor("user-2", "bia@email.com", "id-b", "refresh-b")

private fun web(server: FakeBff, tabs: FakeTabSharedStore = FakeTabSharedStore()) =
    AuthHarness(persistentSession = false, tabStore = tabs) { server.handle(this, it) }

private fun mobile(server: FakeBff) = AuthHarness { server.handle(this, it) }

private fun AuthHarness.userId() = (session.state.value as? AuthState.SignedIn)?.user?.userId

private val testDispatchers = object : DispatcherProvider {
    override val io = Dispatchers.Unconfined
    override val main = Dispatchers.Unconfined
    override val default = Dispatchers.Unconfined
}

private fun AuthHarness.runner(unsent: UnsentChanges? = null) = SessionApplicationRunner(
    session,
    events,
    SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
    cleanup,
    testDispatchers,
    unsent,
)

private suspend fun awaitReal(condition: suspend () -> Boolean) = withContext(Dispatchers.Default) {
    withTimeout(5.seconds) { while (!condition()) delay(10.milliseconds) }
}

class AnotherUserOnRenewalTest {

    private suspend fun signedInAsA(harness: AuthHarness) =
        harness.session.establish(sessionResponse("id-a", "refresh-a"))

    private fun harnesses(server: () -> FakeBff) = listOf(
        server().let { it to web(it) },
        server().let { it to mobile(it) },
    )

    private fun changedCookie() = FakeBff().apply { refresh = WebAnswer.ok(otherUser()) }

    @Test
    fun `GIVEN a renewal that brings another user THEN the session is cleared and there is no token`() = runTest {
        harnesses(::changedCookie).forEach { (_, h) ->
            signedInAsA(h)

            assertNull(h.session.getIdToken(forceRefresh = true))

            assertIs<AuthState.SignedOut>(h.session.state.value)
            assertNull(h.session.currentIdToken())
            assertNull(h.session.currentUserId())
            assertNull(h.store.value)
            assertEquals("user-1", h.session.refusedUsers.tryReceive().getOrNull())
        }
    }

    @Test
    fun `GIVEN callers waiting for the renewal THEN none of them gets the token of the other user`() = runTest {
        harnesses { FakeBff().apply { refresh = WebAnswer(HttpStatusCode.OK, otherUser(), gate = CompletableDeferred()) } }
            .forEach { (server, h) ->
                signedInAsA(h)

                val first = async { h.session.getIdToken(forceRefresh = true) }
                server.refresh.reached.await()
                val second = async { h.session.getIdToken(forceRefresh = true) }
                val third = async { h.session.getIdToken(forceRefresh = true, rejectedToken = "id-a") }
                testScheduler.runCurrent()
                server.refresh.gate?.complete(Unit)

                assertNull(first.await())
                assertNull(second.await())
                assertNull(third.await())
                assertEquals(1, h.requestsTo(REFRESH).size)
            }
    }

    @Test
    fun `GIVEN an expired token WHEN the renewal brings another user THEN no request goes with its token`() = runTest {
        val expired = {
            changedCookie().apply {
                me = { WebAnswer(HttpStatusCode.Unauthorized, errorBody("TOKEN_EXPIRED")) }
            }
        }
        harnesses(expired).forEach { (_, h) ->
            signedInAsA(h)

            assertFails { h.accounts.syncAccount() }

            assertTrue(h.requestsTo(ME).isNotEmpty())
            assertTrue(h.requests.none { it.bearer() == "id-b" })
            assertIs<AuthState.SignedOut>(h.session.state.value)
        }
    }

    @Test
    fun `GIVEN a renewal of the same user THEN the session goes on`() = runTest {
        val h = web(FakeBff())
        signedInAsA(h)

        assertEquals("id-a", h.session.getIdToken(forceRefresh = true))
        assertEquals("user-1", h.userId())
    }
}

class SessionRestoreRetryTest {

    private fun TestScope.restored(harness: AuthHarness) = async { harness.session.restore() }

    @Test
    fun `GIVEN a 429 with Retry-After WHEN restoring on the web THEN it waits that long and signs in`() = runTest {
        val h = web(FakeBff().apply {
            refresh = WebAnswer.limited(10)
            refreshNext = WebAnswer.ok(sessionBody("id-a", "refresh-a"))
        })

        restored(h).await()

        assertEquals(10_000, currentTime)
        assertEquals("user-1", h.userId())
        assertEquals(2, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN a failure that lasts WHEN restoring on the web THEN it is unavailable after the retries`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.unavailable() })

        restored(h).await()

        assertIs<AuthState.Unavailable>(h.session.state.value)
        assertEquals(5, h.requestsTo(REFRESH).size)
        assertEquals(15_000, currentTime)
    }

    @Test
    fun `GIVEN no network WHEN restoring on the web THEN it is unavailable and never the login`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.offline() })

        restored(h).await()

        assertIs<AuthState.Unavailable>(h.session.state.value)
        assertEquals(5, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN a wait past the restore limit WHEN restoring on the web THEN it gives up at once`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.limited(31) })

        restored(h).await()

        assertIs<AuthState.Unavailable>(h.session.state.value)
        assertEquals(1, h.requestsTo(REFRESH).size)
        assertEquals(0, currentTime)
    }

    @Test
    fun `GIVEN slow answers WHEN restoring on the web THEN the total limit stops the retries`() = runTest {
        val time = TestTimeSource()
        val h = AuthHarness(persistentSession = false, timeSource = time) {
            time += 20.seconds
            jsonResponse(this, HttpStatusCode.ServiceUnavailable, errorBody("SERVICE_UNAVAILABLE"))
        }

        restored(h).await()

        assertIs<AuthState.Unavailable>(h.session.state.value)
        assertEquals(2, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN a retry that is cancelled THEN the session is unavailable again`() = runTest {
        val server = FakeBff().apply { refresh = WebAnswer.limited(31) }
        val h = web(server)
        h.session.restore()
        server.refresh = WebAnswer(HttpStatusCode.OK, otherUser(), gate = CompletableDeferred())

        val retry = launch { h.auth.retryRestore() }
        server.refresh.reached.await()
        retry.cancelAndJoin()

        assertIs<AuthState.Unavailable>(h.session.state.value)
    }

    @Test
    fun `GIVEN a refused cookie WHEN restoring on the web THEN it goes to the login at once`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.refused() })

        restored(h).await()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertEquals(1, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN an unavailable session THEN there is no token and nothing is asked for it`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.limited(61) })
        h.session.restore()

        assertNull(h.session.getIdToken(forceRefresh = true))

        assertEquals(1, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN an unavailable session WHEN trying again THEN it restores`() = runTest {
        val server = FakeBff().apply { refresh = WebAnswer.limited(61) }
        val h = web(server)
        h.session.restore()
        server.refresh = WebAnswer.ok(sessionBody("id-a", "refresh-a"))

        h.auth.retryRestore()

        assertEquals("user-1", h.userId())
    }

    @Test
    fun `GIVEN a session that is not unavailable WHEN trying again THEN nothing happens`() = runTest {
        val h = web(FakeBff().apply { refresh = WebAnswer.refused() })
        h.session.restore()

        h.auth.retryRestore()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertEquals(1, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN a stored session WHEN the renewal fails on mobile THEN it opens with the cached user at once`() =
        runTest {
            listOf(WebAnswer.unavailable(), WebAnswer.limited(30), WebAnswer.offline()).forEach { failure ->
                val server = FakeBff()
                val h = mobile(server)
                h.session.establish(sessionResponse("id-a", "refresh-a"))
                server.refresh = failure

                h.session.restore()

                assertEquals("user-1", h.userId())
                assertEquals(1, h.requestsTo(REFRESH).size)
                assertEquals(0, currentTime)
            }
        }

    @Test
    fun `GIVEN no stored session WHEN restoring on mobile THEN it goes to the login without asking`() = runTest {
        val h = mobile(FakeBff())

        h.session.restore()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertTrue(h.requests.isEmpty())
    }

    @Test
    fun `GIVEN the server is down at start THEN the account is synced only after the session comes back`() = runTest {
        val server = FakeBff().apply { refresh = WebAnswer.limited(61) }
        val h = web(server)

        h.runner().onCreate()
        awaitReal { h.session.state.value == AuthState.Unavailable }
        assertTrue(h.requestsTo(ME).isEmpty())
        server.refresh = WebAnswer.ok(sessionBody("id-a", "refresh-a"))
        h.session.retryRestore()

        awaitReal { h.requestsTo(ME).isNotEmpty() }
    }
}

class OfflineSignOutTest {

    private suspend fun signedIn(server: FakeBff, tabs: FakeTabSharedStore = FakeTabSharedStore()) =
        web(server, tabs).also { it.session.establish(sessionResponse("id-a", "refresh-a")) }

    @Test
    fun `GIVEN the server answers WHEN signing out THEN one call is enough and nothing is marked`() = runTest {
        val tabs = FakeTabSharedStore()
        val h = signedIn(FakeBff(), tabs)

        h.auth.signOut()

        assertEquals(1, h.requestsTo(SIGN_OUT).size)
        assertNull(tabs.values[PENDING_MARK])
        assertIs<AuthState.SignedOut>(h.session.state.value)
    }

    @Test
    fun `GIVEN the server fails WHEN signing out THEN it is repeated without a token and marked`() = runTest {
        val tabs = FakeTabSharedStore()
        val h = signedIn(FakeBff().apply { signOut = WebAnswer.unavailable() }, tabs)

        h.auth.signOut()

        val calls = h.requestsTo(SIGN_OUT)
        assertEquals("id-a", calls.first().bearer())
        assertNull(calls.last().bearer())
        assertTrue(calls.size >= 2)
        assertContains(tabs.values.keys, PENDING_MARK)
        assertIs<AuthState.SignedOut>(h.session.state.value)
    }

    @Test
    fun `GIVEN the token cannot be renewed WHEN signing out THEN the call without a token still goes`() = runTest {
        val server = FakeBff().apply {
            refresh = WebAnswer.unavailable()
            signOut = WebAnswer.unauthenticated()
        }
        val tabs = FakeTabSharedStore()
        val h = web(server, tabs)
        h.session.establish(sessionResponseFor("user-1", "ana@email.com", "old-id", "refresh-a", expired = true))

        h.auth.signOut()

        assertEquals(listOf<String?>(null), h.requestsTo(SIGN_OUT).map { it.bearer() })
        assertNull(tabs.values[PENDING_MARK])
        assertIs<AuthState.SignedOut>(h.session.state.value)
    }

    @Test
    fun `GIVEN a mark left behind WHEN opening with the server down THEN the session is not restored`() = runTest {
        val server = FakeBff().apply { signOut = WebAnswer.offline() }
        val tabs = FakeTabSharedStore().apply { put(PENDING_MARK, "true") }
        val h = web(server, tabs)

        h.session.restore()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertTrue(h.requestsTo(REFRESH).isEmpty())
        assertNull(h.requestsTo(SIGN_OUT).single().bearer())
        assertContains(tabs.values.keys, PENDING_MARK)
    }

    @Test
    fun `GIVEN a mark left behind WHEN the server answers THEN it is removed and the session stays closed`() =
        runTest {
            listOf(WebAnswer(HttpStatusCode.NoContent), WebAnswer.unauthenticated()).forEach { answer ->
                val tabs = FakeTabSharedStore().apply { put(PENDING_MARK, "true") }
                val h = web(FakeBff().apply { signOut = answer }, tabs)

                h.session.restore()

                assertIs<AuthState.SignedOut>(h.session.state.value)
                assertTrue(h.requestsTo(REFRESH).isEmpty())
                assertNull(tabs.values[PENDING_MARK])
            }
        }

    @Test
    fun `GIVEN a mark left behind WHEN signing in THEN it is removed`() = runTest {
        val tabs = FakeTabSharedStore().apply { put(PENDING_MARK, "true") }
        val h = web(FakeBff(), tabs)

        h.session.establish(sessionResponse("id-a", "refresh-a"))

        assertNull(tabs.values[PENDING_MARK])
    }

    @Test
    fun `GIVEN a fetch that fails with an Error WHEN signing out THEN the session is cleared and marked`() = runTest {
        val tabs = FakeTabSharedStore()
        val h = AuthHarness(persistentSession = false, tabStore = tabs) { throw Error("Fail to fetch") }
        h.session.establish(sessionResponse("id-a", "refresh-a"))

        h.auth.signOut()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertContains(tabs.values.keys, PENDING_MARK)
        assertEquals(1, h.googleSupport.cleared)
    }

    @Test
    fun `GIVEN a sign out THEN the mark is written before the first attempt`() = runTest {
        val tabs = FakeTabSharedStore()
        var markedOnCall: String? = null
        val h = AuthHarness(persistentSession = false, tabStore = tabs) {
            markedOnCall = tabs.values[PENDING_MARK]
            jsonResponse(this, HttpStatusCode.NoContent, "")
        }
        h.session.establish(sessionResponse("id-a", "refresh-a"))

        h.auth.signOut()

        assertEquals("true", markedOnCall)
        assertNull(tabs.values[PENDING_MARK])
    }

    @Test
    fun `GIVEN the session ends during the first attempt THEN there is no second call`() = runTest {
        val server = FakeBff().apply { signOut = WebAnswer(null, gate = CompletableDeferred()) }
        val h = signedIn(server)

        val signingOut = async { h.auth.signOut() }
        server.signOut.reached.await()
        h.session.invalidate()
        server.signOut.gate?.complete(Unit)
        signingOut.await()

        assertEquals(1, h.requestsTo(SIGN_OUT).size)
    }

    @Test
    fun `GIVEN mobile WHEN the sign out fails THEN nothing is repeated`() = runTest {
        val h = mobile(FakeBff().apply { signOut = WebAnswer(HttpStatusCode.BadRequest, errorBody("MALFORMED_REQUEST")) })
        h.session.establish(sessionResponse("id-a", "refresh-a"))

        h.auth.signOut()

        assertEquals(1, h.requestsTo(SIGN_OUT).size)
        assertIs<AuthState.SignedOut>(h.session.state.value)
    }
}

class OtherTabTest {

    private val server = FakeBff()
    private val tabs = FakeTabSharedStore()

    private suspend fun openTab() = web(server, tabs).also { it.session.restore() }

    @Test
    fun `GIVEN two tabs WHEN one reloads or renews THEN the other stays`() = runTest {
        val first = openTab()
        first.session.establish(sessionResponse("id-a", "refresh-a"))
        val id = tabs.values[LOGIN_ID]

        val reloaded = openTab()
        reloaded.session.getIdToken(forceRefresh = true)
        first.session.followOtherTabs()

        assertEquals(id, tabs.values[LOGIN_ID])
        assertEquals("user-1", first.userId())
        assertEquals("user-1", reloaded.userId())
    }

    @Test
    fun `GIVEN two tabs WHEN one changes the password THEN the other stays`() = runTest {
        val first = openTab()
        val second = openTab()

        second.session.replaceSessionAfter { sessionResponse("id-new", "refresh-new") }
        first.session.followOtherTabs()

        assertEquals("user-1", first.userId())
    }

    private suspend fun signedInTab() =
        openTab().also { it.session.establish(sessionResponse("id-a", "refresh-a")) }

    private fun otherTabSignedIn() = tabs.put(LOGIN_ID, "another-login")

    @Test
    fun `GIVEN another sign in of the same account THEN the tab renews and stays`() = runTest {
        val h = signedInTab()
        val renewals = h.requestsTo(REFRESH).size
        otherTabSignedIn()

        h.session.followOtherTabs()
        h.session.followOtherTabs()

        assertEquals("user-1", h.userId())
        assertEquals(renewals + 1, h.requestsTo(REFRESH).size)
    }

    @Test
    fun `GIVEN another account or a refusal THEN the tab ends and reports it`() = runTest {
        listOf(WebAnswer.ok(otherUser()), WebAnswer.refused()).forEach { answer ->
            server.refresh = WebAnswer.ok(sessionBody("id-a", "refresh-a"))
            val h = signedInTab()
            server.refresh = answer
            otherTabSignedIn()

            h.session.followOtherTabs()

            assertIs<AuthState.SignedOut>(h.session.state.value)
            assertEquals("user-1", h.session.refusedUsers.tryReceive().getOrNull())
        }
    }

    @Test
    fun `GIVEN a sign out pending in another tab THEN the tab ends without renewing`() = runTest {
        val h = signedInTab()
        val renewals = h.requestsTo(REFRESH).size
        tabs.put(PENDING_MARK, "true")
        otherTabSignedIn()

        h.session.followOtherTabs()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertEquals(renewals, h.requestsTo(REFRESH).size)
        assertEquals("user-1", h.session.refusedUsers.tryReceive().getOrNull())
    }

    @Test
    fun `GIVEN the renewal fails after another tab changed THEN the tab is cleared`() = runTest {
        val h = signedInTab()
        server.refresh = WebAnswer.unavailable()
        otherTabSignedIn()

        h.session.followOtherTabs()

        assertIs<AuthState.SignedOut>(h.session.state.value)
        assertEquals("user-1", h.session.refusedUsers.tryReceive().getOrNull())
    }

    @Test
    fun `GIVEN each sign in THEN a new identifier is written and it is not the user id`() = runTest {
        val h = openTab()

        h.session.establish(sessionResponse("id-a", "refresh-a"))
        val first = tabs.values.getValue(LOGIN_ID)
        h.session.establish(sessionResponse("id-a", "refresh-a"))

        assertNotEquals(first, tabs.values[LOGIN_ID])
        assertFalse("user-1" in tabs.values.getValue(LOGIN_ID))
    }

}

class UnsentChangesNoticeTest {

    private suspend fun refusedWith(pending: Int): AuthHarness {
        val server = FakeBff()
        val h = web(server)
        h.runner(UnsentChanges(MutableStateFlow(pending))).onCreate()
        awaitReal { h.userId() == "user-1" }
        server.refresh = WebAnswer.refused()
        assertNull(h.session.getIdToken(forceRefresh = true))
        return h
    }

    @Test
    fun `GIVEN unsent changes WHEN the session is refused THEN their number is kept`() = runTest {
        val h = refusedWith(3)

        awaitReal { h.notices.get().unsentChanges == 3 }
    }

    @Test
    fun `GIVEN nothing to send WHEN the session is refused THEN there is no notice`() = runTest {
        val h = refusedWith(0)

        h.cleanup.onSessionRefused("user-1", 0)

        assertEquals(0, h.notices.get().unsentChanges)
    }

    @Test
    fun `GIVEN the notice WHEN signing in or up THEN it is removed`() = runTest {
        val h = AuthHarness { jsonResponse(this, HttpStatusCode.OK, sessionBody("id-a", "refresh-a")) }
        h.cleanup.onSessionRefused("user-1", 2)
        assertEquals(2, h.notices.get().unsentChanges)

        h.auth.signIn("ana@email.com", "password-1")
        assertEquals(0, h.notices.get().unsentChanges)

        h.cleanup.onSessionRefused("user-1", 2)
        h.auth.signUp("Ana", "ana@email.com", "password-1")
        assertEquals(0, h.notices.get().unsentChanges)
    }
}
