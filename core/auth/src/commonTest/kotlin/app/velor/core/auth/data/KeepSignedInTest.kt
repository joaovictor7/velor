package app.velor.core.auth.data

import app.velor.contract.ApiHeaders
import app.velor.core.auth.usecase.SignUpUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.AuthError
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

private const val SIGN_UP = "/v1/auth/sign-up"
private const val SIGN_IN = "/v1/auth/sign-in"
private const val GOOGLE = "/v1/auth/google"
private const val REFRESH = "/v1/auth/refresh"
private const val ME = "/v1/me"

private val logins = listOf<Pair<String, suspend (AuthHarness) -> Unit>>(
    SIGN_IN to { it.auth.signIn("ana@email.com", "secret-pass-1") },
    GOOGLE to { it.auth.signInWithGoogle("google-token", "nonce") },
    SIGN_UP to { it.auth.signUp("Ana", "ana@email.com", "secret-pass-1") },
)

/** Holds a request until the test answers it. */
private class PendingAnswer(val status: HttpStatusCode = HttpStatusCode.OK) {
    val reached = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
}

private fun keepHarness(persistentSession: Boolean = false, vararg pending: PendingAnswer): AuthHarness {
    val queue = pending.toMutableList()
    return AuthHarness(persistentSession = persistentSession) { request ->
        val answer = queue.removeFirstOrNull()
        answer?.reached?.complete(Unit)
        answer?.release?.await()
        val status = answer?.status ?: HttpStatusCode.OK
        when {
            status != HttpStatusCode.OK -> jsonResponse(this, status, errorBody("INVALID_CREDENTIALS"))
            request.url.encodedPath == ME -> jsonResponse(this, status, ME_BODY)
            else -> jsonResponse(this, status, sessionBody("id-a", "refresh-a"))
        }
    }
}

private fun HttpRequestData.keepSignedInHeader() = headers[ApiHeaders.KEEP_SIGNED_IN]

private fun AuthHarness.headerSentTo(path: String) = requestsTo(path).single().keepSignedInHeader()

class KeepSignedInHeaderTest {

    @Test
    fun `GIVEN the option is checked on the web WHEN logging in THEN every route receives the header`() = runTest {
        logins.forEach { (path, login) ->
            val h = keepHarness()
            h.keepSignedIn.setKeepSignedIn(true)

            login(h)

            assertEquals("true", h.headerSentTo(path), path)
        }
    }

    @Test
    fun `GIVEN the option is unchecked on the web WHEN logging in THEN no route receives the header`() = runTest {
        logins.forEach { (path, login) ->
            val h = keepHarness()

            login(h)

            assertNull(h.headerSentTo(path), path)
        }
    }

    @Test
    fun `GIVEN the option is checked WHEN the token is renewed THEN the renewal does not receive the header`() = runTest {
        val h = keepHarness()
        h.keepSignedIn.setKeepSignedIn(true)
        h.auth.signIn("ana@email.com", "secret-pass-1")
        h.keepSignedIn.setKeepSignedIn(true)

        h.session.getIdToken(forceRefresh = true)

        assertNull(h.headerSentTo(REFRESH))
    }

    @Test
    fun `GIVEN the sign up is unavailable WHEN the fallback sign in runs THEN it keeps the header`() = runTest {
        val h = AuthHarness(persistentSession = false) { request ->
            when (request.url.encodedPath) {
                SIGN_UP -> jsonResponse(this, HttpStatusCode.ServiceUnavailable, errorBody("SERVICE_UNAVAILABLE"))
                ME -> jsonResponse(this, HttpStatusCode.OK, ME_BODY)
                else -> jsonResponse(this, HttpStatusCode.OK, sessionBody("id-a", "refresh-a"))
            }
        }
        val signUp = SignUpUseCase(h.auth, SyncAccountBestEffortUseCase(SyncAccountUseCase(h.accounts)))
        h.keepSignedIn.setKeepSignedIn(true)

        signUp("Ana", "ana@email.com", "secret-pass-1")

        assertEquals("true", h.requestsTo(SIGN_UP).first().keepSignedInHeader())
        assertEquals("true", h.headerSentTo(SIGN_IN))
        assertFalse(h.keepSignedIn.keepSignedIn.value)
    }

    @Test
    fun `GIVEN the app keeps the session WHEN checking and logging in THEN it has no effect and never locks`() = runTest {
        logins.forEach { (path, login) ->
            val pending = PendingAnswer()
            val h = keepHarness(persistentSession = true, pending)
            h.keepSignedIn.setKeepSignedIn(true)

            assertFalse(h.keepSignedIn.isAvailable)
            assertFalse(h.keepSignedIn.keepSignedIn.value)

            val running = launch { login(h) }
            pending.reached.await()
            assertFalse(h.keepSignedIn.isLocked.value, path)
            pending.release.complete(Unit)
            running.join()

            assertNull(h.headerSentTo(path), path)
        }
    }
}

class KeepSignedInChoiceTest {

    @Test
    fun `GIVEN the option is checked WHEN a login succeeds THEN it goes back to unchecked and unlocked`() = runTest {
        logins.forEach { (path, login) ->
            val h = keepHarness()
            h.keepSignedIn.setKeepSignedIn(true)

            login(h)

            assertFalse(h.keepSignedIn.keepSignedIn.value, path)
            assertFalse(h.keepSignedIn.isLocked.value, path)
        }
    }

    @Test
    fun `GIVEN the option is checked WHEN a login fails THEN it stays checked and unlocked`() = runTest {
        logins.forEach { (path, login) ->
            val h = keepHarness(pending = arrayOf(PendingAnswer(HttpStatusCode.Unauthorized).apply { release.complete(Unit) }))
            h.keepSignedIn.setKeepSignedIn(true)

            assertFailsWith<AuthError>(path) { login(h) }

            assertTrue(h.keepSignedIn.keepSignedIn.value, path)
            assertFalse(h.keepSignedIn.isLocked.value, path)
        }
    }

    @Test
    fun `GIVEN a login is running WHEN changing the option THEN nothing changes`() = runTest {
        logins.forEach { (path, login) ->
            listOf(true, false).forEach { chosen ->
                val pending = PendingAnswer(HttpStatusCode.Unauthorized)
                val h = keepHarness(pending = arrayOf(pending))
                h.keepSignedIn.setKeepSignedIn(chosen)

                val running = launch { runCatching { login(h) } }
                pending.reached.await()
                assertTrue(h.keepSignedIn.isLocked.value, path)
                h.keepSignedIn.setKeepSignedIn(!chosen)

                assertEquals(chosen, h.keepSignedIn.keepSignedIn.value, path)
                pending.release.complete(Unit)
                running.join()
                assertFalse(h.keepSignedIn.isLocked.value, path)
            }
        }
    }

    @Test
    fun `GIVEN a login is running WHEN it is cancelled THEN the option is unlocked and stays checked`() = runTest {
        logins.forEach { (path, login) ->
            val pending = PendingAnswer()
            val h = keepHarness(pending = arrayOf(pending))
            h.keepSignedIn.setKeepSignedIn(true)

            val running = launch { login(h) }
            pending.reached.await()
            running.cancelAndJoin()

            assertFalse(h.keepSignedIn.isLocked.value, path)
            assertTrue(h.keepSignedIn.keepSignedIn.value, path)
        }
    }

    @Test
    fun `GIVEN two overlapping logins WHEN only the first ends THEN the option is still locked`() = runTest {
        val first = PendingAnswer(HttpStatusCode.Unauthorized)
        val second = PendingAnswer(HttpStatusCode.Unauthorized)
        val h = keepHarness(pending = arrayOf(first, second))

        val firstLogin = launch { runCatching { h.auth.signIn("ana@email.com", "secret-pass-1") } }
        first.reached.await()
        val secondLogin = launch { runCatching { h.auth.signInWithGoogle("google-token", "nonce") } }
        second.reached.await()

        first.release.complete(Unit)
        firstLogin.join()
        assertTrue(h.keepSignedIn.isLocked.value)
        h.keepSignedIn.setKeepSignedIn(true)
        assertFalse(h.keepSignedIn.keepSignedIn.value)

        second.release.complete(Unit)
        secondLogin.join()
        assertFalse(h.keepSignedIn.isLocked.value)
    }
}
