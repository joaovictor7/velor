package app.velor.core.auth.usecase

import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.model.auth.StartDestination
import app.velor.core.domain.model.consent.ConsentDocument
import app.velor.core.domain.model.consent.ConsentStatus
import app.velor.core.domain.model.consent.ConsentVersion
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.verify.VerifyMode.Companion.exactly
import dev.mokkery.verifySuspend
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ResolveStartDestinationUseCaseTest {

    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val endpoint = mock<BffEndpointRepository>(MockMode.autoUnit)
    private val pending = ConsentStatus(listOf(ConsentVersion(ConsentDocument.TERMS, "2026-01")))

    private suspend fun resolve(state: AuthState, baseUrl: String = "http://bff.test"): StartDestination {
        every { auth.authState } returns MutableStateFlow(state)
        everySuspend { endpoint.getBaseUrl() } returns baseUrl
        return ResolveStartDestinationUseCase(auth, endpoint)()
    }

    private fun signedIn(
        emailVerified: Boolean = true,
        providers: List<AuthProvider> = listOf(AuthProvider.PASSWORD),
        consent: ConsentStatus? = null,
    ) = AuthState.SignedIn(AuthUser("user-1", "ana@email.com", "Ana", emailVerified, providers, consent))

    @Test
    fun `GIVEN no session WHEN resolving THEN it goes to the login`() = runTest {
        assertEquals(StartDestination.LOGIN, resolve(AuthState.SignedOut))
    }

    @Test
    fun `GIVEN no server WHEN resolving THEN it is unavailable`() = runTest {
        assertEquals(StartDestination.UNAVAILABLE, resolve(AuthState.SignedOut, baseUrl = ""))
    }

    @Test
    fun `GIVEN an unverified e-mail and a pending consent WHEN resolving THEN the e-mail comes first`() = runTest {
        assertEquals(StartDestination.CHECK_EMAIL, resolve(signedIn(emailVerified = false, consent = pending)))
    }

    @Test
    fun `GIVEN a verified e-mail and a pending consent WHEN resolving THEN it asks for the acceptance`() = runTest {
        assertEquals(StartDestination.CONSENT, resolve(signedIn(consent = pending)))
    }

    @Test
    fun `GIVEN a Google user with a pending consent WHEN resolving THEN it asks for the acceptance`() = runTest {
        val google = signedIn(providers = listOf(AuthProvider.GOOGLE), consent = pending)

        assertEquals(StartDestination.CONSENT, resolve(google))
    }

    @Test
    fun `GIVEN an unknown consent WHEN resolving THEN it opens the app`() = runTest {
        assertEquals(StartDestination.HOME, resolve(signedIn(consent = null)))
    }

    @Test
    fun `GIVEN an accepted consent WHEN resolving THEN it opens the app`() = runTest {
        assertEquals(StartDestination.HOME, resolve(signedIn(consent = ConsentStatus(emptyList()))))
    }

    @Test
    fun `GIVEN an unavailable session WHEN resolving THEN it tries again and stays unavailable`() = runTest {
        assertEquals(StartDestination.UNAVAILABLE, resolve(AuthState.Unavailable))

        verifySuspend(exactly(1)) { auth.retryRestore() }
    }

    @Test
    fun `GIVEN an unavailable session WHEN the retry restores it THEN it opens the app`() = runTest {
        val state = MutableStateFlow<AuthState>(AuthState.Unavailable)
        every { auth.authState } returns state
        everySuspend { endpoint.getBaseUrl() } returns "http://bff.test"
        everySuspend { auth.retryRestore() } calls { state.value = signedIn() }

        assertEquals(StartDestination.HOME, ResolveStartDestinationUseCase(auth, endpoint)())
    }

    @Test
    fun `GIVEN a known session WHEN resolving THEN nothing is restored again`() = runTest {
        resolve(AuthState.SignedOut)

        verifySuspend(exactly(0)) { auth.retryRestore() }
    }
}
