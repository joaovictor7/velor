package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignInWithGoogleUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.auth.util.GoogleNonceGenerator
import app.velor.core.domain.model.auth.Account
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.GoogleCredentialResult
import app.velor.core.domain.model.auth.GoogleNonce
import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.model.consent.LegalDocuments
import app.velor.core.domain.provider.GoogleCredentialRequester
import app.velor.core.domain.provider.GoogleSignInSupport
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.testing.provider.FakeLegalDocumentsProvider
import app.velor.core.testing.repository.FakeKeepSignedInRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import app.velor.feature.login.presentation.message.LoginMessage
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class WelcomeViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val health = mock<BffHealthRepository> { everySuspend { check(any()) } returns BffHealthResult.Ok }
    private val warmUpServer = WarmUpServerUseCase(health, CoroutineScope(Dispatchers.Unconfined))
    private val endpoint = mock<BffEndpointRepository>()
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<LoginMessage>()
    private var keepSignedIn = FakeKeepSignedInRepository()

    private class FakeRequester(private val answer: suspend (GoogleNonce) -> GoogleCredentialResult) :
        GoogleCredentialRequester {
        var calls = 0

        override suspend fun request(nonce: GoogleNonce): GoogleCredentialResult {
            calls++
            return answer(nonce)
        }
    }

    private class FakeGoogleSupport(override val isAvailable: Boolean) : GoogleSignInSupport {
        override suspend fun clearCredentialState() = Unit
    }

    private val legal = LegalDocuments("dev-1", "dev-1", "https://velor.app/terms", null)

    private fun viewModel(overrideAllowed: Boolean = true, googleAvailable: Boolean = true): WelcomeViewModel {
        every { endpoint.isOverrideAllowed } returns overrideAllowed
        everySuspend { accounts.syncAccount() } returns googleAccount
        return WelcomeViewModel(
            analyticSender = analyticSender,
            bffEndpointRepository = endpoint,
            googleSignInSupport = FakeGoogleSupport(googleAvailable),
            legalDocumentsProvider = FakeLegalDocumentsProvider(legal),
            accountNotices = mock<AccountNoticeRepository> { everySuspend { get() } returns AccountNotices() },
            signInWithGoogleUseCase = SignInWithGoogleUseCase(
                auth,
                SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
                GoogleNonceGenerator(),
            ),
            messenger = messenger,
            warmUpServer = warmUpServer,
            keepSignedInRepository = keepSignedIn,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, WelcomeScreenAnalytic),
        )
    }

    private val googleAccount =
        Account("user-1", "ana@gmail.com", true, listOf(AuthProvider.GOOGLE), "2026-01-01T00:00:00Z")

    private fun granting() = FakeRequester { GoogleCredentialResult.Success("google-id-token", it.raw) }

    private fun shown() = messenger.shown.map { it.message }

    @Test
    fun `GIVEN the session is kept by the app WHEN opening THEN keeping signed in is not offered`() {
        val viewModel = viewModel()

        assertFalse(viewModel.uiState.value.keepSignedInAvailable)
    }

    @Test
    fun `GIVEN the option is available WHEN checking and unchecking it THEN the repository and the state follow`() {
        keepSignedIn = FakeKeepSignedInRepository(isAvailable = true)
        val viewModel = viewModel()

        assertTrue(viewModel.uiState.value.keepSignedInAvailable)
        assertFalse(viewModel.uiState.value.keepSignedIn)

        WelcomeIntent.SetKeepSignedIn(true).execute(viewModel)

        assertTrue(keepSignedIn.keepSignedIn.value)
        assertTrue(viewModel.uiState.value.keepSignedIn)

        WelcomeIntent.SetKeepSignedIn(false).execute(viewModel)

        assertFalse(keepSignedIn.keepSignedIn.value)
        assertFalse(viewModel.uiState.value.keepSignedIn)
    }

    @Test
    fun `GIVEN the option is available WHEN it changes or locks elsewhere THEN the state follows`() {
        keepSignedIn = FakeKeepSignedInRepository(isAvailable = true)
        val viewModel = viewModel()

        keepSignedIn.setKeepSignedIn(true)
        keepSignedIn.setLocked(true)

        assertTrue(viewModel.uiState.value.keepSignedIn)
        assertTrue(viewModel.uiState.value.keepSignedInLocked)

        keepSignedIn.setLocked(false)

        assertFalse(viewModel.uiState.value.keepSignedInLocked)
    }

    @Test
    fun `GIVEN the welcome screen WHEN opening the sign in THEN it navigates to the sign in`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.openSignIn()

            val event = assertIs<WelcomeUiEvent.NavigateTo>(awaitItem())
            assertEquals(NavigationModel(SignInNavKey), event.navigationModel)
        }
    }

    @Test
    fun `GIVEN the welcome screen WHEN opening the sign up THEN it navigates to the name step`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.openSignUp()

            val event = assertIs<WelcomeUiEvent.NavigateTo>(awaitItem())
            assertEquals(NavigationModel(SignUpNameNavKey), event.navigationModel)
        }
    }

    @Test
    fun `GIVEN the server override is allowed WHEN opening the dev server THEN it navigates there`() = runTest {
        val viewModel = viewModel(overrideAllowed = true)

        viewModel.uiEvent.test {
            viewModel.openDevServer()

            val event = assertIs<WelcomeUiEvent.NavigateTo>(awaitItem())
            assertEquals(NavigationModel(DevServerNavKey), event.navigationModel)
        }
    }

    @Test
    fun `GIVEN the server override is not allowed WHEN opening the dev server THEN nothing happens`() = runTest {
        val viewModel = viewModel(overrideAllowed = false)

        viewModel.uiEvent.test {
            viewModel.openDevServer()

            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN Google is available WHEN opening THEN the state says so`() {
        assertTrue(viewModel(googleAvailable = true).uiState.value.googleAvailable)
        assertFalse(viewModel(googleAvailable = false).uiState.value.googleAvailable)
    }

    @Test
    fun `GIVEN Google is unavailable WHEN tapping Google THEN nothing is requested and nothing is shown`() = runTest {
        val viewModel = viewModel(googleAvailable = false)
        val requester = granting()

        viewModel.signInWithGoogle(requester)

        assertEquals(0, requester.calls)
        assertFalse(viewModel.uiState.value.googleLoading)
        assertTrue(shown().isEmpty())
    }

    @Test
    fun `GIVEN a credential WHEN tapping Google THEN the BFF gets the token and the nonce and loading ends`() =
        runTest {
            val viewModel = viewModel()

            viewModel.signInWithGoogle(granting())

            verifySuspend { auth.signInWithGoogle("google-id-token", any()) }
            assertFalse(viewModel.uiState.value.googleLoading)
            assertTrue(shown().isEmpty())
        }

    @Test
    fun `GIVEN the sheet is open WHEN tapping Google again THEN it asks only once and loading shows meanwhile`() =
        runTest {
            val viewModel = viewModel()
            val gate = CompletableDeferred<GoogleCredentialResult>()
            val requester = FakeRequester { gate.await() }

            viewModel.signInWithGoogle(requester)
            viewModel.signInWithGoogle(requester)

            assertEquals(1, requester.calls)
            assertTrue(viewModel.uiState.value.googleLoading)

            gate.complete(GoogleCredentialResult.Cancelled)

            assertFalse(viewModel.uiState.value.googleLoading)
            assertEquals(1, requester.calls)
        }

    @Test
    fun `GIVEN the person cancels WHEN tapping Google THEN it is silent and the button is free again`() = runTest {
        val viewModel = viewModel()

        viewModel.signInWithGoogle(FakeRequester { GoogleCredentialResult.Cancelled })

        assertTrue(shown().isEmpty())
        assertFalse(viewModel.uiState.value.googleLoading)
        verifySuspend(VerifyMode.not) { auth.signInWithGoogle(any(), any()) }
    }

    @Test
    fun `GIVEN configured links WHEN reading the state THEN the legal links are exposed`() {
        val state = viewModel().uiState.value

        assertEquals("https://velor.app/terms", state.termsUrl)
        assertNull(state.privacyUrl)
    }

    @Test
    fun `GIVEN an e-mail used by another method WHEN tapping Google THEN the message guides the person`() = runTest {
        val viewModel = viewModel()
        everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.AccountExistsWithOtherProvider()

        viewModel.signInWithGoogle(FakeRequester { GoogleCredentialResult.Success("token", it.raw) })

        assertEquals(listOf(LoginMessage.GoogleAccountExists), shown())
        assertFalse(viewModel.uiState.value.googleLoading)
    }

    @Test
    fun `GIVEN no Google account WHEN tapping Google THEN the message says to add one`() = runTest {
        val viewModel = viewModel()

        viewModel.signInWithGoogle(FakeRequester { GoogleCredentialResult.NoGoogleAccount })

        assertEquals(listOf(LoginMessage.GoogleNoAccount), shown())
        assertFalse(viewModel.uiState.value.googleLoading)
    }

    @Test
    fun `GIVEN Google unavailable on the device WHEN tapping Google THEN the unavailable message is shown`() = runTest {
        val viewModel = viewModel()

        viewModel.signInWithGoogle(FakeRequester { GoogleCredentialResult.Unavailable })

        assertEquals(listOf(LoginMessage.GoogleUnavailable), shown())
    }

    @Test
    fun `GIVEN a failure getting the credential WHEN tapping Google THEN the failure message is shown`() = runTest {
        val viewModel = viewModel()

        viewModel.signInWithGoogle(FakeRequester { GoogleCredentialResult.Failure(IllegalStateException("x")) })

        assertEquals(listOf(LoginMessage.GoogleFailed), shown())
    }

    @Test
    fun `GIVEN no internet at the BFF WHEN tapping Google THEN the network message is shown`() = runTest {
        everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.Network()
        val viewModel = viewModel()

        viewModel.signInWithGoogle(granting())

        assertEquals(listOf(LoginMessage.NetworkError), shown())
        assertFalse(viewModel.uiState.value.googleLoading)
    }

    @Test
    fun `GIVEN the attempt limit with a wait WHEN tapping Google THEN the message carries the seconds`() = runTest {
        everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.TooManyRequests(30)
        val viewModel = viewModel()

        viewModel.signInWithGoogle(granting())

        assertEquals(listOf<LoginMessage>(LoginMessage.TooManyRequestsWait(30)), shown())
    }

    @Test
    fun `GIVEN the attempt limit without a wait WHEN tapping Google THEN the generic limit message is shown`() =
        runTest {
            everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.TooManyRequests(null)
            val viewModel = viewModel()

            viewModel.signInWithGoogle(granting())

            assertEquals(listOf(LoginMessage.TooManyRequests), shown())
        }

    @Test
    fun `GIVEN the BFF refuses the token WHEN tapping Google THEN the failure message is shown`() = runTest {
        everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.InvalidCredentials()
        val viewModel = viewModel()

        viewModel.signInWithGoogle(granting())

        assertEquals(listOf(LoginMessage.GoogleFailed), shown())
    }

    @Test
    fun `GIVEN the BFF is down WHEN tapping Google THEN the unavailable message is shown`() = runTest {
        everySuspend { auth.signInWithGoogle(any(), any()) } throws AuthError.ServiceUnavailable()
        val viewModel = viewModel()

        viewModel.signInWithGoogle(granting())

        assertEquals(listOf(LoginMessage.ServiceUnavailable), shown())
    }

    @Test
    fun `GIVEN the opened screen WHEN reading the state THEN there is a nonce ready for the Web button`() {
        assertTrue(viewModel().uiState.value.googleNonce != null)
    }

    @Test
    fun `GIVEN a credential from the button WHEN completing THEN the BFF gets it and the nonce is renewed`() = runTest {
        val viewModel = viewModel()
        val nonce = viewModel.uiState.value.googleNonce!!

        viewModel.completeGoogleSignIn(GoogleCredentialResult.Success("web-id-token", nonce.raw))

        verifySuspend { auth.signInWithGoogle("web-id-token", nonce.raw) }
        assertFalse(viewModel.uiState.value.googleLoading)
        assertTrue(viewModel.uiState.value.googleNonce !== nonce)
        assertTrue(shown().isEmpty())
    }

    @Test
    fun `GIVEN a failure from the button WHEN completing THEN the failure message is shown and the nonce is renewed`() =
        runTest {
            val viewModel = viewModel()
            val nonce = viewModel.uiState.value.googleNonce!!

            viewModel.completeGoogleSignIn(GoogleCredentialResult.Failure(null))

            assertEquals(listOf(LoginMessage.GoogleFailed), shown())
            assertTrue(viewModel.uiState.value.googleNonce !== nonce)
        }

    @Test
    fun `GIVEN the script could not load WHEN completing as unavailable THEN the unavailable message is shown`() =
        runTest {
            val viewModel = viewModel()

            viewModel.completeGoogleSignIn(GoogleCredentialResult.Unavailable)

            assertEquals(listOf(LoginMessage.GoogleUnavailable), shown())
            assertFalse(viewModel.uiState.value.googleLoading)
        }

    @Test
    fun `GIVEN the BFF is answering WHEN the button delivers another credential THEN it is not sent twice`() = runTest {
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.signInWithGoogle(any(), any()) } calls { gate.await() }
        val viewModel = viewModel()
        val nonce = viewModel.uiState.value.googleNonce!!

        viewModel.completeGoogleSignIn(GoogleCredentialResult.Success("first", nonce.raw))
        viewModel.completeGoogleSignIn(GoogleCredentialResult.Success("second", nonce.raw))

        assertTrue(viewModel.uiState.value.googleLoading)
        verifySuspend(VerifyMode.exactly(1)) { auth.signInWithGoogle(any(), any()) }

        gate.complete(Unit)

        assertFalse(viewModel.uiState.value.googleLoading)
    }

    @Test
    fun `GIVEN the window is closed WHEN completing as cancelled THEN it is silent`() = runTest {
        val viewModel = viewModel()

        viewModel.completeGoogleSignIn(GoogleCredentialResult.Cancelled)

        assertTrue(shown().isEmpty())
        assertFalse(viewModel.uiState.value.googleLoading)
    }

    @Test
    fun `GIVEN Google is unavailable WHEN the button delivers a credential THEN it is ignored`() = runTest {
        val viewModel = viewModel(googleAvailable = false)

        viewModel.completeGoogleSignIn(GoogleCredentialResult.Success("web-id-token", "raw"))

        verifySuspend(VerifyMode.not) { auth.signInWithGoogle(any(), any()) }
    }
}
