package app.velor.core.auth.data

import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.PendingEmailChange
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

private fun signInHarness(noticeStore: FakeSecureStringStore = FakeSecureStringStore()) =
    AuthHarness(noticeStore) { request ->
        if (request.url.encodedPath == "/v1/me") ok(ME_BODY) else ok(sessionBody("new-id", "new-refresh"))
    }

class SessionAndNoticesTest {

    @Test
    fun `a session refused by the own password change ends and leaves the maybe changed notice`() = runTest {
        val h = AuthHarness { refuse(HttpStatusCode.Unauthorized, "UNAUTHENTICATED") }.signedIn()
        val listener = h.listenToSession()

        assertFailsWith<AuthError.InvalidSession> { h.accounts.changePassword("current-pass-1", "new-pass-22") }

        assertEquals(AuthState.SignedOut, h.session.state.value)
        assertTrue(h.notices.get().passwordMaybeChanged)
        listener.cancel()
    }

    @Test
    fun `an unknown 401 ends the session without erasing anything`() = runTest {
        val h = harness(me = { refuse(HttpStatusCode.Unauthorized, "A_CODE_FROM_A_NEWER_CONTRACT") }).signedIn()
        val listener = h.listenToSession()

        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.awaitRefusal()

        assertEquals(AuthState.SignedOut, h.session.state.value)
        assertTrue(h.eraser.erased.isEmpty())
        listener.cancel()
    }

    @Test
    fun `an unknown 401 with an uncertain marker pending erases the data`() = runTest {
        val h = harness(
            deletion = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") },
            me = { refuse(HttpStatusCode.Unauthorized, "A_CODE_FROM_A_NEWER_CONTRACT") },
        ).signedIn()
        val listener = h.listenToSession()
        assertFailsWith<AuthError> { h.deleteAccount("x") }

        assertFailsWith<AuthError.InvalidSession> { h.accounts.syncAccount() }
        h.awaitRefusal()

        assertEquals(listOf("user-1"), h.eraser.erased)
        listener.cancel()
    }

    @Test
    fun `an unknown 401 on the renewal ends the session`() = runTest {
        val h = harness(refresh = { refuse(HttpStatusCode.Unauthorized, "A_CODE_FROM_A_NEWER_CONTRACT") }).signedIn()

        val token = h.session.getIdToken(forceRefresh = true)

        assertNull(token)
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `wrong credentials on sign in are not affected by the unknown 401 rule`() = runTest {
        val h = AuthHarness { refuse(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS") }

        assertFailsWith<AuthError.InvalidCredentials> { h.auth.signIn("ana@email.com", "wrong-pass-1") }

        assertEquals(AuthState.Loading, h.session.state.value)
    }

    @Test
    fun `signing in as another user clears the pending e-mail change of the previous one`() = runTest {
        val h = signInHarness()
        h.notices.savePendingEmailChange(PendingEmailChange("user-9", "outro@email.com"))

        h.auth.signIn("ana@email.com", "secret-pass-1")

        assertNull(h.notices.get().pendingEmailChange)
    }

    @Test
    fun `the pending change of the same user is kept until the new e-mail is used`() = runTest {
        val h = signInHarness()
        h.notices.savePendingEmailChange(PendingEmailChange("user-1", "novo@email.com"))

        h.auth.signIn("ana@email.com", "secret-pass-1")
        assertEquals("novo@email.com", h.notices.get().pendingEmailChange?.newEmail)

        h.auth.signIn("novo@email.com", "secret-pass-1")
        assertNull(h.notices.get().pendingEmailChange)
    }

    @Test
    fun `a pending e-mail change older than its validity is ignored`() = runTest {
        val h = signInHarness()
        h.notices.savePendingEmailChange(PendingEmailChange("user-1", "novo@email.com"))

        h.nowMillis += 4 * 24 * 60 * 60 * 1000L

        assertNull(h.notices.get().pendingEmailChange)
    }

    @Test
    fun `clearing for a user keeps the pending change of another one`() = runTest {
        val h = signInHarness()
        h.notices.savePendingEmailChange(PendingEmailChange("user-9", "outro@email.com"))

        h.notices.clearForUser("user-1")

        assertEquals("outro@email.com", h.notices.get().pendingEmailChange?.newEmail)
    }

    @Test
    fun `signing up clears the password changed notice of another person`() = runTest {
        val h = signInHarness()
        h.notices.markPasswordChanged()

        h.auth.signUp("Ana", "ana@email.com", "secret-pass-1")

        assertTrue(!h.notices.get().passwordChanged)
    }

    @Test
    fun `leaving the screen during the sign in still clears the notice and syncs the account`() = runTest {
        val store = FakeSecureStringStore()
        val h = signInHarness(store)
        h.notices.markPasswordChanged()
        store.gate = CompletableDeferred()
        val signIn = SignInUseCase(h.auth, SyncAccountBestEffortUseCase(SyncAccountUseCase(h.accounts)))
        val job = launch(Dispatchers.Unconfined) { signIn("ana@email.com", "secret-pass-1") }
        store.gateReached.await()

        job.cancel()
        store.gate?.complete(Unit)
        job.join()

        assertTrue(!h.notices.get().passwordChanged)
        assertTrue(h.requestsTo("/v1/me").isNotEmpty())
    }
}
