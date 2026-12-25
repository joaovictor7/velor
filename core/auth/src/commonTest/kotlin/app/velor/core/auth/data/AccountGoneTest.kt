package app.velor.core.auth.data

import app.velor.core.auth.data.repository.AccountNoticeRepositoryImpl
import app.velor.core.auth.data.session.SessionApplicationRunner
import app.velor.core.auth.usecase.AccountDataCleanup
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.DeletionStage
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val GONE = "ACCOUNT_NOT_FOUND"

private class AccountCall(val name: String, val run: suspend (AuthHarness) -> Unit)

private val accountCalls = listOf(
    AccountCall("GET me") { it.accounts.syncAccount() },
    AccountCall("PATCH me") { it.accounts.updateDisplayName("Ana") },
    AccountCall("POST email") { it.accounts.changeEmail("novo@email.com", "current-pass-1") },
    AccountCall("POST password") { it.accounts.changePassword("current-pass-1", "new-pass-22") },
)

private fun goneHarness() = harnessForAll { refuse(HttpStatusCode.Unauthorized, GONE) }

private fun harnessForAll(reply: Reply) = AuthHarness { reply() }

class AccountGoneTest {

    @Test
    fun `account not found on each account route erases the data of the session user and ends the session`() =
        runTest {
            accountCalls.forEach { call ->
                val h = goneHarness().signedIn()
                var stageWhenErasing: DeletionStage? = null
                h.eraser.onErase = { stageWhenErasing = h.stage() }

                assertFailsWith<AuthError.AccountNotFound>(call.name) { call.run(h) }
                h.settleGone()

                assertEquals(DeletionStage.Confirmed, stageWhenErasing, call.name)
                assertEquals(listOf("user-1"), h.eraser.erased, call.name)
                assertNull(h.stage(), call.name)
                assertEquals(AuthState.SignedOut, h.session.state.value, call.name)
                assertTrue(h.notices.get().accountGone, call.name)
                assertNull(h.store.value, call.name)
            }
        }

    @Test
    fun `account not found on the session renewal ends the session and erases the data`() = runTest {
        val h = harness(refresh = { refuse(HttpStatusCode.Unauthorized, GONE) }).signedIn()
        var stageWhenErasing: DeletionStage? = null
        h.eraser.onErase = { stageWhenErasing = h.stage() }

        assertNull(h.session.getIdToken(forceRefresh = true))
        h.settleGone()

        assertEquals(DeletionStage.Confirmed, stageWhenErasing)
        assertEquals(listOf("user-1"), h.eraser.erased)
        assertNull(h.stage())
        assertEquals(AuthState.SignedOut, h.session.state.value)
        assertTrue(h.notices.get().accountGone)
    }

    @Test
    fun `account not found while restoring the session opens signed out and erases the data`() = runTest {
        val h = harness(refresh = { refuse(HttpStatusCode.Unauthorized, GONE) }).signedIn()

        h.session.restore()
        h.settleGone()

        assertEquals(AuthState.SignedOut, h.session.state.value)
        assertEquals(listOf("user-1"), h.eraser.erased)
        assertTrue(h.notices.get().accountGone)
    }

    @Test
    fun `the application runner erases the data signalled by the renewal`() = runTest {
        val h = harness(refresh = { refuse(HttpStatusCode.Unauthorized, GONE) }).signedIn()
        val runner = SessionApplicationRunner(
            h.session,
            h.events,
            SyncAccountBestEffortUseCase(SyncAccountUseCase(h.accounts)),
            h.cleanup,
            object : DispatcherProvider {
                override val io = Dispatchers.Default
                override val main = Dispatchers.Default
                override val default = Dispatchers.Default
            },
        )

        runner.onCreate()
        withContext(Dispatchers.Default) {
            withTimeout(5.seconds) { while (h.eraser.erased.isEmpty() || h.stage() != null) delay(10) }
        }

        assertEquals(listOf("user-1"), h.eraser.erased)
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `a late answer of an old session erases only the old user and keeps the current session`() = runTest {
        val reached = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val h = harness(me = {
            reached.complete(Unit)
            release.await()
            refuse(HttpStatusCode.Unauthorized, GONE)
        }).signedIn()

        val late = async { runCatching { h.accounts.syncAccount() } }
        reached.await()
        h.session.establish(sessionResponseFor("user-2", "bia@email.com", "id-2", "refresh-2"))
        release.complete(Unit)
        assertIs<AuthError.AccountNotFound>(late.await().exceptionOrNull())
        h.settleGone()

        assertEquals(listOf("user-1"), h.eraser.erased)
        val state = assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("user-2", state.user.userId)
        assertEquals("id-2", h.session.getIdToken(forceRefresh = false))
        assertFalse(h.notices.get().accountGone)
        assertNull(h.stage())
    }

    @Test
    fun `a late answer of a deleted account does not touch the account recreated with the same e-mail`() = runTest {
        val reached = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val h = harness(me = {
            reached.complete(Unit)
            release.await()
            refuse(HttpStatusCode.Unauthorized, GONE)
        }).signedIn()

        val late = async { runCatching { h.accounts.updateDisplayName("Ana") } }
        reached.await()
        h.session.invalidate()
        h.session.establish(sessionResponseFor("user-2", "ana@email.com", "id-2", "refresh-2"))
        release.complete(Unit)
        late.await()
        h.settleGone()

        assertEquals(listOf("user-1"), h.eraser.erased)
        assertEquals("user-2", assertIs<AuthState.SignedIn>(h.session.state.value).user.userId)
        assertEquals("id-2", h.session.getIdToken(forceRefresh = false))
        assertFalse(h.notices.get().accountGone)
    }

    @Test
    fun `a cleanup that stops halfway is repeated on the next opening and the notice survives`() = runTest {
        val h = goneHarness().signedIn()
        h.eraser.failWith = IllegalStateException("process died")

        assertFailsWith<AuthError.AccountNotFound> { h.accounts.syncAccount() }
        h.settleGone()

        assertEquals(DeletionStage.Confirmed, h.stage())
        assertEquals(AuthState.SignedOut, h.session.state.value)

        val reopenedNotices = AccountNoticeRepositoryImpl(h.noticeStore) { h.nowMillis }
        val eraser = FakeEraser()
        val reopened = AccountDataCleanup(eraser, reopenedNotices)
        assertEquals(listOf("user-1"), reopened.resumePending())

        assertEquals(listOf("user-1"), eraser.erased)
        assertTrue(reopenedNotices.get().deletions.isEmpty())
        assertTrue(reopenedNotices.get().accountGone)
    }

    @Test
    fun `signing in again clears the account gone notice`() = runTest {
        val h = AuthHarness { request ->
            when (request.url.encodedPath) {
                "/v1/auth/sign-in" -> ok(sessionBody("id-2", "refresh-2"))
                else -> refuse(HttpStatusCode.Unauthorized, GONE)
            }
        }.signedIn()
        assertFailsWith<AuthError.AccountNotFound> { h.accounts.syncAccount() }
        assertTrue(h.notices.get().accountGone)

        h.auth.signIn("ana@email.com", "pass-1234")

        assertFalse(h.notices.get().accountGone)
    }

    @Test
    fun `answers that do not say the account is gone erase nothing`() = runTest {
        val refusals = listOf<Pair<String, Reply>>(
            "invalid refresh token" to { refuse(HttpStatusCode.Unauthorized, "INVALID_REFRESH_TOKEN") },
            "unauthenticated" to { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") },
            "token expired" to { refuse(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED") },
            "service unavailable" to { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") },
            "internal 500" to { refuse(HttpStatusCode.InternalServerError, "INTERNAL") },
            "unknown code" to { refuse(HttpStatusCode.Unauthorized, "A_CODE_FROM_A_NEWER_CONTRACT") },
            "forbidden" to { refuse(HttpStatusCode.Forbidden, "CURRENT_PASSWORD_INCORRECT") },
            "network" to { throw IOException("offline") },
        )
        refusals.forEach { (name, reply) ->
            val h = harnessForAll(reply).signedIn()
            val listener = h.listenToSession()

            accountCalls.forEach { call -> val _ = runCatching { call.run(h) } }
            val _ = runCatching { h.session.getIdToken(forceRefresh = true) }
            h.settleGone()

            assertTrue(h.eraser.erased.isEmpty(), name)
            assertNull(h.stage(), name)
            assertFalse(h.notices.get().accountGone, name)
            listener.cancel()
        }
    }

    @Test
    fun `a renewal that brings another user sends nothing with its token and erases nothing`() = runTest {
        val h = AuthHarness { request ->
            when {
                request.url.encodedPath == "/v1/auth/refresh" ->
                    ok(sessionBodyFor("user-2", "bia@email.com", "id-2", "refresh-2"))
                request.bearer() == "id-2" -> refuse(HttpStatusCode.Unauthorized, GONE)
                else -> refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED")
            }
        }
        h.session.establish(sessionResponseFor("user-1", "ana@email.com", "id-1", "refresh-1", expired = true))

        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.settleGone()

        assertTrue(h.requests.none { it.bearer() == "id-2" })
        assertTrue(h.eraser.erased.isEmpty())
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `an answer to a token this process never issued erases nothing`() = runTest {
        val h = harness().signedIn()

        h.session.accountGone("a-token-from-somewhere-else")
        h.session.accountGone(null)
        h.settleGone()

        assertTrue(h.eraser.erased.isEmpty())
        assertNull(h.stage())
        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertFalse(h.notices.get().accountGone)
    }
}
