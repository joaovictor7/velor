package app.velor.core.auth.usecase

import app.velor.core.auth.data.AuthHarness
import app.velor.core.auth.data.ME_BODY
import app.velor.core.auth.data.noContent
import app.velor.core.auth.data.ok
import app.velor.core.auth.data.refuse
import app.velor.core.auth.data.sessionBodyFor
import app.velor.core.auth.util.GoogleNonceGenerator
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import app.velor.core.domain.provider.GoogleCredentialRequester
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class FakeRequester(private val answer: (GoogleNonce) -> GoogleCredentialResult) : GoogleCredentialRequester {
    val nonces = mutableListOf<GoogleNonce>()

    override suspend fun request(nonce: GoogleNonce): GoogleCredentialResult {
        nonces += nonce
        return answer(nonce)
    }
}

private fun succeeding() = FakeRequester { GoogleCredentialResult.Success("google-id-token", it.raw) }

private fun googleHarness(google: () -> HttpStatusCode = { HttpStatusCode.OK }, code: String = "") =
    AuthHarness { request ->
        when (request.url.encodedPath) {
            "/v1/auth/google" ->
                if (google() == HttpStatusCode.OK) {
                    ok(sessionBodyFor("user-1", "ana@gmail.com", "google-id", "google-refresh"))
                } else {
                    refuse(google(), code)
                }
            "/v1/me" -> ok(ME_BODY)
            else -> noContent()
        }
    }

private fun AuthHarness.useCase() = SignInWithGoogleUseCase(
    auth,
    SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
    GoogleNonceGenerator(),
)

class SignInWithGoogleUseCaseTest {

    @Test
    fun `GIVEN a credential WHEN signing in THEN the session is established and the account is synced`() = runTest {
        val h = googleHarness()
        val requester = succeeding()

        val outcome = h.useCase()(requester)

        assertEquals(GoogleSignInOutcome.SIGNED_IN, outcome)
        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals(1, h.requestsTo("/v1/auth/google").size)
        assertTrue(h.requestsTo("/v1/me").isNotEmpty())
    }

    @Test
    fun `GIVEN a credential WHEN signing in THEN the id token goes to the BFF and Google got the hashed nonce`() =
        runTest {
            val h = googleHarness()
            val requester = succeeding()

            h.useCase()(requester)

            val body = (h.requestsTo("/v1/auth/google").single().body as TextContent).text
            assertTrue("google-id-token" in body)
            val nonce = requester.nonces.single()
            assertEquals(GoogleNonceGenerator.of(nonce.raw).hashed, nonce.hashed)
            assertTrue(nonce.raw in body)
            assertTrue(nonce.hashed !in body)
        }

    @Test
    fun `GIVEN two attempts WHEN signing in THEN each one asks Google with a different nonce`() = runTest {
        val h = googleHarness()
        val requester = succeeding()

        h.useCase()(requester)
        h.useCase()(requester)

        assertEquals(2, requester.nonces.map { it.hashed }.toSet().size)
    }

    @Test
    fun `GIVEN a credential delivered by the platform WHEN completing THEN the token and its raw nonce go to the BFF`() =
        runTest {
            val h = googleHarness()
            val useCase = h.useCase()
            val nonce = useCase.newNonce()

            val outcome = useCase.complete(GoogleCredentialResult.Success("web-id-token", nonce.raw))

            assertEquals(GoogleSignInOutcome.SIGNED_IN, outcome)
            assertIs<AuthState.SignedIn>(h.session.state.value)
            val body = (h.requestsTo("/v1/auth/google").single().body as TextContent).text
            assertTrue("web-id-token" in body)
            assertTrue(h.requestsTo("/v1/me").isNotEmpty())
        }

    @Test
    fun `GIVEN two attempts WHEN asking for nonces THEN each one is new and carries its own hash`() {
        val useCase = googleHarness().useCase()

        val first = useCase.newNonce()
        val second = useCase.newNonce()

        assertTrue(first.raw != second.raw)
        assertEquals(GoogleNonceGenerator.of(first.raw).hashed, first.hashed)
    }

    @Test
    fun `GIVEN a closed window WHEN completing THEN there is no error and nothing is called`() = runTest {
        val h = googleHarness()

        assertEquals(GoogleSignInOutcome.CANCELLED, h.useCase().complete(GoogleCredentialResult.Cancelled))
        assertTrue(h.requests.isEmpty())
    }

    @Test
    fun `GIVEN a failed or unavailable platform result WHEN completing THEN it throws the matching error`() = runTest {
        val h = googleHarness()

        assertFailsWith<AuthError.GoogleSignInUnavailable> {
            h.useCase().complete(GoogleCredentialResult.Unavailable)
        }
        assertFailsWith<AuthError.Unknown> { h.useCase().complete(GoogleCredentialResult.Failure(null)) }
        assertTrue(h.requests.isEmpty())
    }

    @Test
    fun `GIVEN a cancelled sheet WHEN signing in THEN nothing is called and there is no error`() = runTest {
        val h = googleHarness()

        val outcome = h.useCase()(FakeRequester { GoogleCredentialResult.Cancelled })

        assertEquals(GoogleSignInOutcome.CANCELLED, outcome)
        assertTrue(h.requests.isEmpty())
        assertTrue(h.session.state.value !is AuthState.SignedIn)
    }

    @Test
    fun `GIVEN an e-mail used by another sign in method WHEN signing in THEN it fails with a specific error`() =
        runTest {
            val h = googleHarness(google = { HttpStatusCode.Conflict }, code = "ACCOUNT_EXISTS_WITH_OTHER_PROVIDER")

            assertFailsWith<AuthError.AccountExistsWithOtherProvider> { h.useCase()(succeeding()) }
            assertTrue(h.session.state.value !is AuthState.SignedIn)
        }

    @Test
    fun `GIVEN no Google account on the device WHEN signing in THEN it fails with NoGoogleAccount`() = runTest {
        val h = googleHarness()

        assertFailsWith<AuthError.NoGoogleAccount> {
            h.useCase()(FakeRequester { GoogleCredentialResult.NoGoogleAccount })
        }
        assertTrue(h.requests.isEmpty())
    }

    @Test
    fun `GIVEN Google unavailable WHEN signing in THEN it fails with GoogleSignInUnavailable`() = runTest {
        val h = googleHarness()

        assertFailsWith<AuthError.GoogleSignInUnavailable> {
            h.useCase()(FakeRequester { GoogleCredentialResult.Unavailable })
        }
        assertTrue(h.requests.isEmpty())
    }

    @Test
    fun `GIVEN a failure getting the credential WHEN signing in THEN it fails with Unknown carrying the cause`() =
        runTest {
            val h = googleHarness()
            val cause = IllegalStateException("boom")

            val error = assertFailsWith<AuthError.Unknown> {
                h.useCase()(FakeRequester { GoogleCredentialResult.Failure(cause) })
            }

            assertEquals(cause, error.cause)
            assertTrue(h.requests.isEmpty())
        }

    @Test
    fun `GIVEN the BFF refuses the token WHEN signing in THEN it fails with InvalidCredentials and no session`() =
        runTest {
            val h = googleHarness({ HttpStatusCode.Unauthorized }, "INVALID_CREDENTIALS")

            assertFailsWith<AuthError.InvalidCredentials> { h.useCase()(succeeding()) }

            assertTrue(h.session.state.value !is AuthState.SignedIn)
            assertTrue(h.requestsTo("/v1/me").isEmpty())
        }

    @Test
    fun `GIVEN the rate limit WHEN signing in THEN it fails with TooManyRequests`() = runTest {
        val h = googleHarness({ HttpStatusCode.TooManyRequests }, "RATE_LIMITED")

        assertFailsWith<AuthError.TooManyRequests> { h.useCase()(succeeding()) }
    }

    @Test
    fun `GIVEN a signed in account WHEN signing out THEN the Google credential state is cleared`() = runTest {
        val h = googleHarness()
        h.useCase()(succeeding())

        h.auth.signOut()

        assertEquals(1, h.googleSupport.cleared)
        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `GIVEN clearing the credential state fails WHEN signing out THEN the sign out still completes`() = runTest {
        val h = googleHarness()
        h.useCase()(succeeding())
        h.googleSupport.clearFailsWith = IllegalStateException("no provider")

        h.auth.signOut()

        assertEquals(AuthState.SignedOut, h.session.state.value)
    }

    @Test
    fun `GIVEN a signed in account WHEN the session is invalidated THEN the Google credential state is cleared`() =
        runTest {
            val h = googleHarness()
            h.useCase()(succeeding())

            h.auth.invalidateSession()

            assertEquals(1, h.googleSupport.cleared)
            assertEquals(AuthState.SignedOut, h.session.state.value)
        }

    @Test
    fun `GIVEN clearing the credential state fails WHEN invalidating the session THEN it still completes`() =
        runTest {
            val h = googleHarness()
            h.useCase()(succeeding())
            h.googleSupport.clearFailsWith = IllegalStateException("no provider")

            h.auth.invalidateSession()

            assertEquals(1, h.googleSupport.cleared)
            assertEquals(AuthState.SignedOut, h.session.state.value)
        }
}
