package app.velor.core.auth.data

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.DeletionStage
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal typealias Reply = suspend MockRequestHandleScope.() -> HttpResponseData

internal fun MockRequestHandleScope.refuse(status: HttpStatusCode, code: String) =
    jsonResponse(this, status, errorBody(code))

internal fun MockRequestHandleScope.ok(body: String) = jsonResponse(this, HttpStatusCode.OK, body)

internal fun MockRequestHandleScope.noContent() = jsonResponse(this, HttpStatusCode.NoContent, "")

internal fun harness(
    deletion: Reply = { noContent() },
    me: Reply = { ok(ME_BODY) },
    refresh: Reply = { ok(sessionBody("refreshed-id", "refreshed-refresh")) },
) = AuthHarness { request ->
    when (request.url.encodedPath) {
        "/v1/me/deletion" -> deletion()
        "/v1/me" -> me()
        "/v1/auth/refresh" -> refresh()
        else -> refuse(HttpStatusCode.NotFound, "NOT_FOUND")
    }
}

internal suspend fun AuthHarness.signedIn() = apply { session.establish(sessionResponse("old-id", "old-refresh")) }

internal suspend fun AuthHarness.stage() = stageOf("user-1")

internal suspend fun AuthHarness.stageOf(userId: String) =
    notices.get().deletionOf(userId)?.stage

internal suspend fun AuthHarness.resumed(): List<String> = cleanup.resumePending()

class AccountDeletionTest {

    @Test
    fun `the normal deletion erases everything and leaves no marker`() = runTest {
        val h = harness().signedIn()

        h.deleteAccount("secret-pass-1")

        assertEquals(listOf("user-1"), h.eraser.erased)
        assertTrue(h.notices.get().deletions.isEmpty())
        assertNull(h.noticeStore.value)
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `a certain refusal removes the marker and erases nothing`() = runTest {
        listOf(
            HttpStatusCode.Forbidden to "CURRENT_PASSWORD_INCORRECT",
            HttpStatusCode.TooManyRequests to "RATE_LIMITED",
            HttpStatusCode.Conflict to "PASSWORD_NOT_SET",
        ).forEach { (status, code) ->
            val h = harness(deletion = { refuse(status, code) }).signedIn()

            assertFailsWith<AuthError> { h.deleteAccount("x") }

            assertNull(h.stage())
            assertTrue(h.eraser.erased.isEmpty())
            assertIs<AuthState.SignedIn>(h.session.state.value)
        }
    }

    @Test
    fun `an app check refusal without an earlier attempt removes the marker`() = runTest {
        val h = harness(deletion = { refuse(HttpStatusCode.Forbidden, "APP_CHECK_FAILED") }).signedIn()

        assertFailsWith<AuthError.AppNotVerified> { h.deleteAccount("x") }

        assertNull(h.stage())
        assertTrue(h.eraser.erased.isEmpty())
        assertIs<AuthState.SignedIn>(h.session.state.value)
    }

    @Test
    fun `an app check refusal keeps the marker of an earlier uncertain attempt`() = runTest {
        var appCheckRefuses = false
        val h = harness(
            deletion = {
                if (appCheckRefuses) refuse(HttpStatusCode.Forbidden, "APP_CHECK_FAILED")
                else refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE")
            },
        ).signedIn()
        assertFailsWith<AuthError.ServiceUnavailable> { h.deleteAccount("x") }
        appCheckRefuses = true

        assertFailsWith<AuthError.AppNotVerified> { h.deleteAccount("x") }

        assertEquals(DeletionStage.Uncertain, h.stage())
        assertTrue(h.eraser.erased.isEmpty())
        assertIs<AuthState.SignedIn>(h.session.state.value)
    }

    @Test
    fun `an uncertain answer keeps the marker and erases nothing`() = runTest {
        val h = harness(deletion = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") }).signedIn()

        assertFailsWith<AuthError.ServiceUnavailable> { h.deleteAccount("x") }

        assertEquals(DeletionStage.Uncertain, h.stage())
        assertTrue(h.eraser.erased.isEmpty())
        assertIs<AuthState.SignedIn>(h.session.state.value)
    }

    @Test
    fun `a cleanup that fails after the 204 keeps the marker and is repeated on the next opening`() = runTest {
        val h = harness().signedIn()
        h.eraser.failWith = IllegalStateException("disk")

        h.deleteAccount("x")

        assertEquals(DeletionStage.Confirmed, h.stage())
        assertEquals(AuthState.SignedOut, h.session.state.value)
        h.eraser.failWith = null
        assertEquals(listOf("user-1"), h.resumed())
        assertEquals(2, h.eraser.erased.size)
        assertNull(h.stage())
    }

    @Test
    fun `a refused session with an uncertain marker erases the data of that user`() = runTest {
        val h = harness(
            deletion = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") },
            me = { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") },
        ).signedIn()
        val listener = h.listenToSession()
        assertFailsWith<AuthError> { h.deleteAccount("x") }

        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.awaitRefusal()

        assertEquals(listOf("user-1"), h.eraser.erased)
        assertNull(h.stage())
        assertEquals(AuthState.SignedOut, h.session.state.value)
        listener.cancel()
    }

    @Test
    fun `a refused session without a marker erases nothing`() = runTest {
        val h = harness(me = { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") }).signedIn()
        val listener = h.listenToSession()

        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.awaitRefusal()

        assertTrue(h.eraser.erased.isEmpty())
        assertEquals(AuthState.SignedOut, h.session.state.value)
        listener.cancel()
    }

    @Test
    fun `a successful account call after the attempt removes the marker so a later refusal erases nothing`() = runTest {
        var refused = false
        val h = harness(
            deletion = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") },
            me = { if (refused) refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") else ok(ME_BODY) },
        ).signedIn()
        val listener = h.listenToSession()
        assertFailsWith<AuthError> { h.deleteAccount("x") }

        h.accounts.syncAccount()
        assertNull(h.stage())
        refused = true
        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.awaitRefusal()

        assertTrue(h.eraser.erased.isEmpty())
        assertEquals(AuthState.SignedOut, h.session.state.value)
        listener.cancel()
    }

    @Test
    fun `a successful session renewal after the attempt removes the marker`() = runTest {
        val h = harness(deletion = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") }).signedIn()
        assertFailsWith<AuthError> { h.deleteAccount("x") }

        h.session.getIdToken(forceRefresh = true)

        assertNull(h.stage())
    }

    @Test
    fun `only a call that began after the attempt ended counts as proof of life`() = runTest {
        val h = harness()
        h.nowMillis = 2_000
        h.notices.markDeletionUncertain("user-1")

        h.notices.confirmAlive("user-1", startedAtMillis = 1_999)
        h.notices.confirmAlive("user-2", startedAtMillis = 5_000)
        assertEquals(DeletionStage.Uncertain, h.stage())

        h.notices.confirmAlive("user-1", startedAtMillis = 2_000)
        assertNull(h.stage())
    }

    @Test
    fun `a refusal while the request is in flight erases nothing and a restart makes it uncertain`() = runTest {
        val h = harness()
        h.notices.markDeletionInFlight("user-1")

        h.cleanup.onSessionRefused("user-1")
        assertTrue(h.eraser.erased.isEmpty())
        assertEquals(emptyList(), h.resumed())
        assertEquals(DeletionStage.Uncertain, h.stage())

        h.cleanup.onSessionRefused("user-1")
        assertEquals(listOf("user-1"), h.eraser.erased)
    }

    @Test
    fun `leaving the screen during the request does not stop the deletion`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val h = harness(deletion = { gate.await(); noContent() }).signedIn()
        val job = launch(Dispatchers.Unconfined) { h.deleteAccount("x") }

        job.cancel()
        gate.complete(Unit)
        job.join()

        assertEquals(listOf("user-1"), h.eraser.erased)
        assertNull(h.stage())
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `a session refused by the deletion itself erases only after an earlier uncertain attempt`() = runTest {
        val first = harness(deletion = { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") }).signedIn()
        val firstListener = first.listenToSession()
        assertFailsWith<AuthError.InvalidSession> { first.deleteAccount("x") }
        assertTrue(first.eraser.erased.isEmpty())
        assertNull(first.stage())
        firstListener.cancel()

        var refused = false
        val second = harness(
            deletion = {
                if (refused) refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED")
                else refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE")
            },
        ).signedIn()
        val secondListener = second.listenToSession()
        assertFailsWith<AuthError.ServiceUnavailable> { second.deleteAccount("x") }
        refused = true
        assertFailsWith<AuthError.InvalidSession> { second.deleteAccount("x") }

        assertEquals(listOf("user-1"), second.eraser.erased)
        assertNull(second.stage())
        secondListener.cancel()
    }

    @Test
    fun `asking to delete an account already deleted elsewhere keeps the confirmed marker`() = runTest {
        val h = harness(
            deletion = { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") },
            refresh = { refuse(HttpStatusCode.Unauthorized, "ACCOUNT_NOT_FOUND") },
        )
        h.session.establish(sessionResponseFor("user-1", "ana@email.com", "old-id", "old-refresh", expired = true))
        h.eraser.failWith = IllegalStateException("disk")

        assertFailsWith<AuthError.InvalidSession> { h.deleteAccount("secret-pass-1") }

        assertEquals(DeletionStage.Confirmed, h.stageOf("user-1"))
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `an uncertain or in flight mark never demotes a confirmed marker`() = runTest {
        val h = harness().signedIn()
        h.notices.markDeletionConfirmed("user-1")

        h.notices.markDeletionInFlight("user-1")
        h.notices.markDeletionUncertain("user-1")
        h.notices.clearDeletion("user-1")

        assertEquals(DeletionStage.Confirmed, h.stageOf("user-1"))
    }

    @Test
    fun `the cleanup of one user leaves the marker of another user`() = runTest {
        val h = harness().signedIn()
        h.notices.markDeletionUncertain("user-2")

        assertTrue(h.cleanup.eraseAll("user-1"))

        assertEquals(DeletionStage.Uncertain, h.stageOf("user-2"))
        assertNull(h.stageOf("user-1"))
        assertEquals(listOf("user-1"), h.eraser.erased)
    }

    @Test
    fun `a new marker of another user does not replace a confirmed one that was left half done`() = runTest {
        val h = harness().signedIn()
        h.eraser.failWith = IllegalStateException("disk")
        assertEquals(false, h.cleanup.eraseAll("user-1"))
        h.eraser.failWith = null

        h.notices.markDeletionInFlight("user-2")

        assertEquals(DeletionStage.Confirmed, h.stageOf("user-1"))
        assertEquals(listOf("user-1"), h.resumed())
        assertNull(h.stageOf("user-1"))
        assertEquals(DeletionStage.Uncertain, h.stageOf("user-2"))
    }

    @Test
    fun `a failed cleanup of two users is repeated for both on the next opening`() = runTest {
        val h = harness().signedIn()
        h.eraser.failWith = IllegalStateException("disk")
        h.cleanup.eraseAll("user-1")
        h.cleanup.eraseAll("user-2")
        h.eraser.failWith = null

        assertEquals(setOf("user-1", "user-2"), h.resumed().toSet())

        assertNull(h.stageOf("user-1"))
        assertNull(h.stageOf("user-2"))
    }

    @Test
    fun `an uncertain marker is cleared by a certain refusal and by completing`() = runTest {
        val h = harness().signedIn()
        h.notices.markDeletionUncertain("user-1")
        h.notices.markDeletionUncertain("user-2")

        h.notices.clearDeletion("user-1")
        h.notices.completeDeletion("user-2")

        assertTrue(h.notices.get().deletions.isEmpty())
    }
}
