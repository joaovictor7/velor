package app.velor.core.auth.data

import app.velor.contract.ApiHeaders
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AccountRepositoryImplTest {

    private fun harnessAnswering(status: HttpStatusCode, code: String, vararg extra: Pair<String, String>) =
        AuthHarness { jsonResponse(this, status, errorBody(code), *extra) }

    private suspend fun AuthHarness.signedIn() = apply { session.establish(sessionResponse("old-id", "old-refresh")) }

    @Test
    fun `change password replaces both tokens at once and sends the client header`() = runTest {
        val h = AuthHarness { request ->
            when (request.url.encodedPath) {
                "/v1/me/password" -> jsonResponse(this, HttpStatusCode.OK, sessionBody("new-id", "new-refresh"))
                else -> jsonResponse(this, HttpStatusCode.OK, ME_BODY)
            }
        }.signedIn()

        h.accounts.changePassword("current-pass-1", "new-pass-22")

        val request = h.requestsTo("/v1/me/password").single()
        assertEquals("old-id", request.bearer())
        assertNotNull(request.headers[ApiHeaders.CLIENT])
        assertEquals("new-id", h.session.getIdToken(forceRefresh = false))
        assertTrue(h.store.value.orEmpty().contains("new-refresh"))
        assertIs<AuthState.SignedIn>(h.session.state.value)
        h.accounts.syncAccount()
        assertEquals("new-id", h.requestsTo("/v1/me").last().bearer())
    }

    @Test
    fun `wrong current password and missing password do not end the session`() = runTest {
        val wrong = harnessAnswering(HttpStatusCode.Forbidden, "CURRENT_PASSWORD_INCORRECT").signedIn()
        assertFailsWith<AuthError.CurrentPasswordIncorrect> { wrong.accounts.changePassword("x", "new-pass-22") }
        assertFailsWith<AuthError.CurrentPasswordIncorrect> { wrong.accounts.changeEmail("a@b.co", "x") }
        assertFailsWith<AuthError.CurrentPasswordIncorrect> { wrong.accounts.deleteAccount("x") }
        assertIs<AuthState.SignedIn>(wrong.session.state.value)

        val unset = harnessAnswering(HttpStatusCode.Conflict, "PASSWORD_NOT_SET").signedIn()
        assertFailsWith<AuthError.PasswordNotSet> { unset.accounts.changePassword("x", "new-pass-22") }
        assertIs<AuthState.SignedIn>(unset.session.state.value)
    }

    @Test
    fun `password already changed clears the session and leaves a notice for the sign in`() = runTest {
        val h = harnessAnswering(HttpStatusCode.Conflict, "PASSWORD_CHANGED_SIGN_IN_REQUIRED").signedIn()

        assertFailsWith<AuthError.PasswordChangedSignInRequired> { h.accounts.changePassword("a", "new-pass-22") }

        assertEquals(AuthState.SignedOut, h.session.state.value)
        assertTrue(h.notices.get().passwordChanged)
    }

    @Test
    fun `an app check refusal is reported as such and keeps the session`() = runTest {
        val h = harnessAnswering(HttpStatusCode.Forbidden, "APP_CHECK_FAILED").signedIn()

        assertFailsWith<AuthError.AppNotVerified> { h.accounts.changePassword("a", "new-pass-22") }

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("old-id", h.session.getIdToken(forceRefresh = false))
    }

    @Test
    fun `an unavailable service on the password change keeps the session and is reported as such`() = runTest {
        val h = harnessAnswering(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE").signedIn()

        assertFailsWith<AuthError.ServiceUnavailable> { h.accounts.changePassword("a", "new-pass-22") }

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("old-id", h.session.getIdToken(forceRefresh = false))
    }

    @Test
    fun `rate limit carries the retry after seconds`() = runTest {
        val h = harnessAnswering(HttpStatusCode.TooManyRequests, "RATE_LIMITED", "Retry-After" to "540").signedIn()

        val error = assertFailsWith<AuthError.TooManyRequests> { h.accounts.changeEmail("a@b.co", "x") }

        assertEquals(540, error.retryAfterSeconds)
        assertIs<AuthState.SignedIn>(h.session.state.value)
    }

    @Test
    fun `delete sends an empty object for accounts without a password and the password otherwise`() = runTest {
        val h = AuthHarness { jsonResponse(this, HttpStatusCode.NoContent, "") }.signedIn()

        h.accounts.deleteAccount(null)
        h.accounts.deleteAccount("secret-pass-1")

        val bodies = h.requestsTo("/v1/me/deletion").map { it.body.toByteArray().decodeToString() }
        assertEquals("{}", bodies[0].filterNot { it.isWhitespace() })
        assertTrue(bodies[1].contains("secret-pass-1"))
        assertNotNull(h.requestsTo("/v1/me/deletion").first().headers[ApiHeaders.CLIENT])
    }

    @Test
    fun `update display name publishes the answer of the server in the signed in user`() = runTest {
        val h = AuthHarness { jsonResponse(this, HttpStatusCode.OK, ME_BODY) }.signedIn()

        h.accounts.updateDisplayName("Ana Lima")

        val state = h.session.state.value
        assertIs<AuthState.SignedIn>(state)
        assertEquals("Ana Lima", state.user.displayName)
        assertTrue(h.store.value.orEmpty().contains("Ana Lima"))
    }

    @Test
    fun `change email sends the new address with the current password`() = runTest {
        val h = AuthHarness { jsonResponse(this, HttpStatusCode.NoContent, "") }.signedIn()

        h.accounts.changeEmail("novo@email.com", "secret-pass-1")

        val body = h.requestsTo("/v1/me/email").single().body.toByteArray().decodeToString()
        assertTrue(body.contains("novo@email.com") && body.contains("secret-pass-1"))
    }
}
