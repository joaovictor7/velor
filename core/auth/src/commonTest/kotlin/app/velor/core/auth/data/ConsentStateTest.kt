package app.velor.core.auth.data

import app.velor.contract.consent.ConsentDocument
import app.velor.contract.consent.ConsentStatusDto
import app.velor.contract.consent.ConsentVersionDto
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.model.consent.ConsentVersion
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import app.velor.core.domain.model.consent.ConsentDocument as DomainDocument

private val pendingTerms = ConsentStatusDto(true, listOf(ConsentVersionDto(ConsentDocument.TERMS, "2026-01")))
private val accepted = ConsentStatusDto(false, emptyList())

private fun withConsent(consent: ConsentStatusDto?) =
    sessionResponse("id-1", "refresh-1").copy(consent = consent)

private fun consentHarness(
    refresh: suspend MockRequestHandleScope.() -> HttpResponseData = { ok(sessionBody("id-2", "refresh-2")) },
    me: suspend MockRequestHandleScope.() -> HttpResponseData = { ok(ME_BODY) },
    consents: suspend MockRequestHandleScope.() -> HttpResponseData = { ok("""{"required":false,"pending":[]}""") },
) = AuthHarness { request: HttpRequestData ->
    when (request.url.encodedPath) {
        "/v1/auth/refresh" -> refresh()
        "/v1/auth/sign-up" -> ok(sessionBody("id-1", "refresh-1"))
        "/v1/me" -> me()
        "/v1/me/consents" -> consents()
        else -> refuse(HttpStatusCode.NotFound, "NOT_FOUND")
    }
}

private fun AuthHarness.user() = (session.state.value as AuthState.SignedIn).user

class ConsentStateTest {

    @Test
    fun `GIVEN a session without consent WHEN establishing it THEN the consent is unknown and does not block`() =
        runTest {
            val h = consentHarness()

            h.session.establish(withConsent(null))

            assertNull(h.user().consent)
            assertEquals(StartDestination.HOME, h.user().startDestination)
        }

    @Test
    fun `GIVEN a pending document WHEN establishing the session THEN the acceptance is required`() = runTest {
        val h = consentHarness()

        h.session.establish(withConsent(pendingTerms))

        val consent = assertNotNull(h.user().consent)
        assertEquals(listOf(ConsentVersion(DomainDocument.TERMS, "2026-01")), consent.pending)
        assertEquals(StartDestination.CONSENT, h.user().startDestination)
    }

    @Test
    fun `GIVEN everything accepted WHEN establishing the session THEN nothing is required`() = runTest {
        val h = consentHarness()

        h.session.establish(withConsent(accepted))

        assertFalse(assertNotNull(h.user().consent).required)
        assertEquals(StartDestination.HOME, h.user().startDestination)
    }

    @Test
    fun `GIVEN a document unknown to the app WHEN establishing the session THEN it is ignored`() = runTest {
        val h = consentHarness()
        val unknown = ConsentStatusDto(true, listOf(ConsentVersionDto(ConsentDocument.UNKNOWN, "9")))

        h.session.establish(withConsent(unknown))

        assertFalse(assertNotNull(h.user().consent).required)
    }

    @Test
    fun `GIVEN a known consent WHEN the refresh brings none THEN the known consent stays`() = runTest {
        val h = consentHarness()
        h.session.establish(withConsent(pendingTerms))

        h.session.getIdToken(forceRefresh = true)

        assertEquals(StartDestination.CONSENT, h.user().startDestination)
    }

    @Test
    fun `GIVEN a known consent WHEN the refresh answers for another user THEN the consent is dropped`() = runTest {
        val h = consentHarness(
            refresh = { ok(sessionBodyFor("user-2", "bia@email.com", "id-2", "refresh-2")) },
        )
        h.session.establish(withConsent(pendingTerms))

        h.session.getIdToken(forceRefresh = true)

        assertNull(h.user().consent)
    }

    @Test
    fun `GIVEN a stored session WHEN restoring offline THEN the cached state keeps the consent`() = runTest {
        val first = consentHarness()
        first.session.establish(withConsent(pendingTerms))
        val second = consentHarness(refresh = { refuse(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") })
        second.store.value = first.store.value

        second.session.restore()

        assertEquals(StartDestination.CONSENT, second.user().startDestination)
    }

    @Test
    fun `GIVEN an unknown consent WHEN the account answers with a pending one THEN the state requires it`() = runTest {
        val body = ME_BODY_WITHOUT_CONSENT.dropLast(1) +
            ""","consent":{"required":true,"pending":[{"document":"PRIVACY","version":"2026-01"}]}}"""
        val h = consentHarness(me = { ok(body) })
        h.session.establish(withConsent(null))

        val account = h.accounts.syncAccount()

        assertTrue(assertNotNull(account.consent).required)
        assertEquals(StartDestination.CONSENT, h.user().startDestination)
    }

    @Test
    fun `GIVEN a pending consent WHEN the account answers without consent THEN it fails and the state is kept`() = runTest {
        val h = consentHarness(me = { ok(ME_BODY_WITHOUT_CONSENT) })
        h.session.establish(withConsent(pendingTerms))

        assertFailsWith<AuthError.Unknown> { h.accounts.syncAccount() }

        assertEquals(StartDestination.CONSENT, h.user().startDestination)
    }

    @Test
    fun `GIVEN a pending consent WHEN accepting THEN the versions are sent and the state is cleared`() = runTest {
        val h = consentHarness()
        h.session.establish(withConsent(pendingTerms))

        val status = h.accounts.accept(listOf(ConsentVersion(DomainDocument.TERMS, "dev-1")))

        assertFalse(status.required)
        assertEquals(StartDestination.HOME, h.user().startDestination)
        val body = (h.requestsTo("/v1/me/consents").single().body as TextContent).text
        assertTrue("TERMS" in body && "dev-1" in body)
    }

    @Test
    fun `GIVEN a version the server does not accept WHEN accepting THEN it fails with a version mismatch`() =
        runTest {
            val h = consentHarness(consents = { refuse(HttpStatusCode.UnprocessableEntity, "VALIDATION_FAILED") })
            h.session.establish(withConsent(pendingTerms))

            assertFailsWith<AuthError.ConsentVersionMismatch> {
                h.accounts.accept(listOf(ConsentVersion(DomainDocument.TERMS, "dev-1")))
            }
            assertEquals(StartDestination.CONSENT, h.user().startDestination)
        }

    @Test
    fun `GIVEN the embedded versions WHEN signing up THEN the request carries them as accepted`() = runTest {
        val h = consentHarness()

        h.auth.signUp("Ana", "ana@email.com", "secret-pass-1")

        val body = (h.requestsTo("/v1/auth/sign-up").single().body as TextContent).text
        assertTrue("accepted" in body)
        assertTrue("TERMS" in body && "PRIVACY" in body && "dev-1" in body)
    }
}
