package app.velor.core.auth.data

import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.session.SessionEvent
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest

class TokenRaceTest {

    private class Race {
        val oldCallReached = CompletableDeferred<Unit>()
        val releaseOldCall = CompletableDeferred<Unit>()
        val passwordReached = CompletableDeferred<Unit>()
        val releasePassword = CompletableDeferred<Unit>()
        var refreshCalls = 0
    }

    private fun harness(race: Race, oldCallCode: String, holdPassword: Boolean, refreshFails: Boolean = false) =
        AuthHarness { request ->
            when (request.url.encodedPath) {
                "/v1/me/password" -> {
                    race.passwordReached.complete(Unit)
                    if (holdPassword) race.releasePassword.await()
                    jsonResponse(this, HttpStatusCode.OK, sessionBody("new-id", "new-refresh"))
                }
                "/v1/auth/refresh" -> {
                    race.refreshCalls++
                    if (refreshFails) {
                        jsonResponse(this, HttpStatusCode.Unauthorized, errorBody("INVALID_REFRESH_TOKEN"))
                    } else {
                        jsonResponse(this, HttpStatusCode.OK, sessionBody("refreshed-id", "refreshed-refresh"))
                    }
                }
                else -> if (request.bearer() == "old-id") {
                    race.oldCallReached.complete(Unit)
                    race.releaseOldCall.await()
                    jsonResponse(this, HttpStatusCode.Unauthorized, errorBody(oldCallCode))
                } else {
                    jsonResponse(this, HttpStatusCode.OK, ME_BODY)
                }
            }
        }

    // The event is emitted on the engine thread, so it may be handled only after the call has already returned.
    private class Listener(val scope: CoroutineScope, val handled: ReceiveChannel<SessionEvent>) {
        suspend fun awaitHandled() = handled.receive()
        fun cancel() = scope.cancel()
    }

    private fun AuthHarness.listenToSessionEvents(): Listener {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val handled = Channel<SessionEvent>(Channel.UNLIMITED)
        events.events.onEach {
            session.invalidateRejected(it.rejectedToken)
            handled.send(it)
        }.launchIn(scope)
        return Listener(scope, handled)
    }

    @Test
    fun `a refusal of the old token after the change does not end the new session`() = runTest {
        val race = Race()
        val h = harness(race, "UNAUTHENTICATED", holdPassword = false)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()

        val late = async { runCatching { h.accounts.syncAccount() } }
        race.oldCallReached.await()
        h.accounts.changePassword("current-pass-1", "new-pass-22")
        race.releaseOldCall.complete(Unit)
        late.await()
        listener.awaitHandled()

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("new-id", h.session.getIdToken(forceRefresh = false))
        listener.cancel()
    }

    @Test
    fun `a refusal of the old token while the change is still running does not end the session`() = runTest {
        val race = Race()
        val h = harness(race, "UNAUTHENTICATED", holdPassword = true)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()

        val change = async { h.accounts.changePassword("current-pass-1", "new-pass-22") }
        race.passwordReached.await()
        val late = async { runCatching { h.accounts.syncAccount() } }
        race.oldCallReached.await()
        race.releaseOldCall.complete(Unit)
        late.await()
        listener.awaitHandled()
        assertIs<AuthState.SignedIn>(h.session.state.value)
        race.releasePassword.complete(Unit)
        change.await()

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("new-id", h.session.getIdToken(forceRefresh = false))
        listener.cancel()
    }

    @Test
    fun `an expired old token after the change is retried with the new token and never refreshed`() = runTest {
        val race = Race()
        val h = harness(race, "TOKEN_EXPIRED", holdPassword = false, refreshFails = true)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()

        val late = async { h.accounts.syncAccount() }
        race.oldCallReached.await()
        h.accounts.changePassword("current-pass-1", "new-pass-22")
        race.releaseOldCall.complete(Unit)
        late.await()

        assertEquals(0, race.refreshCalls)
        assertIs<AuthState.SignedIn>(h.session.state.value)
        listener.cancel()
    }

    @Test
    fun `a refresh refused with the old refresh token during the change does not end the session`() = runTest {
        val race = Race()
        val h = harness(race, "TOKEN_EXPIRED", holdPassword = true, refreshFails = true)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()

        val change = async { h.accounts.changePassword("current-pass-1", "new-pass-22") }
        race.passwordReached.await()
        val late = async { runCatching { h.accounts.syncAccount() } }
        race.oldCallReached.await()
        race.releaseOldCall.complete(Unit)
        late.await()
        listener.awaitHandled()
        assertIs<AuthState.SignedIn>(h.session.state.value)
        race.releasePassword.complete(Unit)
        change.await()

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("new-id", h.session.getIdToken(forceRefresh = false))
        listener.cancel()
    }

    @Test
    fun `the account sync of the login with the old token does not end the new session`() = runTest {
        val race = Race()
        val h = harness(race, "UNAUTHENTICATED", holdPassword = false)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()
        val sync = SyncAccountBestEffortUseCase(SyncAccountUseCase(h.accounts))

        val late = async { sync() }
        race.oldCallReached.await()
        h.accounts.changePassword("current-pass-1", "new-pass-22")
        race.releaseOldCall.complete(Unit)
        late.await()
        listener.awaitHandled()

        assertIs<AuthState.SignedIn>(h.session.state.value)
        assertEquals("new-id", h.session.getIdToken(forceRefresh = false))
        listener.cancel()
    }

    @Test
    fun `a refusal of the current token still ends the session`() = runTest {
        val race = Race()
        val h = harness(race, "UNAUTHENTICATED", holdPassword = false)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        val listener = h.listenToSessionEvents()

        val call = async { runCatching { h.accounts.syncAccount() } }
        race.oldCallReached.await()
        race.releaseOldCall.complete(Unit)
        call.await()
        h.session.state.first { it == AuthState.SignedOut }

        assertEquals(AuthState.SignedOut, h.session.state.value)
        listener.cancel()
    }

    @Test
    fun `an expired token without a change is still renewed and retried`() = runTest {
        val race = Race()
        val h = harness(race, "TOKEN_EXPIRED", holdPassword = false)
        h.session.establish(sessionResponse("old-id", "old-refresh"))
        race.releaseOldCall.complete(Unit)

        h.accounts.syncAccount()

        assertEquals(1, race.refreshCalls)
        assertEquals("refreshed-id", h.session.getIdToken(forceRefresh = false))
    }
}
