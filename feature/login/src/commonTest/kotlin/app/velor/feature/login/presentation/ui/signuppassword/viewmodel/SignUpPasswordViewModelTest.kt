package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignUpUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.testing.provider.FakeLegalDocumentsProvider
import app.velor.core.testing.repository.FakeKeepSignedInRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignUpPasswordScreenAnalytic
import app.velor.feature.login.presentation.message.LoginMessage
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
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

class SignUpPasswordViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val health = mock<BffHealthRepository> { everySuspend { check(any()) } returns BffHealthResult.Ok }
    private val warmUpServer = WarmUpServerUseCase(health, CoroutineScope(Dispatchers.Unconfined))
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<LoginMessage>()
    private var keepSignedIn = FakeKeepSignedInRepository()

    private fun viewModel(): SignUpPasswordViewModel {
        everySuspend { accounts.syncAccount() } throws AuthError.Network()
        return SignUpPasswordViewModel(
            analyticSender = analyticSender,
            signUpUseCase = SignUpUseCase(auth, SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts))),
            legalDocumentsProvider = FakeLegalDocumentsProvider(),
            messenger = messenger,
            warmUpServer = warmUpServer,
            keepSignedInRepository = keepSignedIn,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, SignUpPasswordScreenAnalytic),
        )
    }

    private fun errorAfterFailing(failure: Throwable): SignUpPasswordError? {
        everySuspend { auth.signUp(any(), any(), any()) } throws failure
        everySuspend { auth.signIn(any(), any()) } throws failure
        val viewModel = viewModel()

        viewModel.signUp("Ana", "ana@email.com", "senha1234")

        assertFalse(viewModel.uiState.value.isLoading)
        return viewModel.uiState.value.error
    }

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

        SignUpPasswordIntent.SetKeepSignedIn(true).execute(viewModel)

        assertTrue(keepSignedIn.keepSignedIn.value)
        assertTrue(viewModel.uiState.value.keepSignedIn)

        SignUpPasswordIntent.SetKeepSignedIn(false).execute(viewModel)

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
    fun `GIVEN a password that breaks the policy WHEN signing up THEN it is weak and the server is not called`() {
        val viewModel = viewModel()

        viewModel.signUp("Ana", "ana@email.com", "abc")

        assertEquals(SignUpPasswordError.WeakPassword, viewModel.uiState.value.error)
        verifySuspend(VerifyMode.not) { auth.signUp(any(), any(), any()) }
    }

    @Test
    fun `GIVEN a valid password WHEN signing up THEN there is no error`() {
        val viewModel = viewModel()

        viewModel.signUp("Ana", "ana@email.com", "senha1234")

        assertNull(viewModel.uiState.value.error)
        verifySuspend { auth.signUp("Ana", "ana@email.com", "senha1234") }
    }

    @Test
    fun `GIVEN an email in use WHEN signing up THEN the error is email already in use`() {
        assertEquals(SignUpPasswordError.EmailAlreadyInUse, errorAfterFailing(AuthError.EmailAlreadyInUse()))
    }

    @Test
    fun `GIVEN the server refuses the password WHEN signing up THEN the error is weak password`() {
        assertEquals(SignUpPasswordError.WeakPassword, errorAfterFailing(AuthError.WeakPassword()))
    }

    @Test
    fun `GIVEN a server failure WHEN signing up THEN only a message is shown`() {
        val failures = listOf(
            AuthError.Network() to LoginMessage.NetworkError,
            AuthError.ServiceUnavailable() to LoginMessage.ServiceUnavailable,
            AuthError.EndpointNotConfigured() to LoginMessage.EndpointNotConfigured,
            AuthError.TooManyRequests(retryAfterSeconds = 30) to LoginMessage.TooManyRequestsWait(30),
            AuthError.TooManyRequests(retryAfterSeconds = null) to LoginMessage.TooManyRequests,
            IllegalStateException("broken") to LoginMessage.UnknownError,
        )

        failures.forEach { (failure, _) -> assertNull(errorAfterFailing(failure)) }

        assertEquals(failures.map { it.second }, messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a field error WHEN clearing it THEN the error is gone`() {
        everySuspend { auth.signUp(any(), any(), any()) } throws AuthError.EmailAlreadyInUse()
        val viewModel = viewModel()
        viewModel.signUp("Ana", "ana@email.com", "senha1234")
        assertTrue(messenger.shown.isEmpty())

        viewModel.clearError()

        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN a field error WHEN signing up again THEN the error is cleared`() {
        everySuspend { auth.signUp(any(), any(), any()) } throws AuthError.EmailAlreadyInUse()
        val viewModel = viewModel()
        viewModel.signUp("Ana", "ana@email.com", "senha1234")
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.signUp(any(), any(), any()) } calls { gate.await() }

        viewModel.signUp("Ana", "ana@email.com", "senha1234")

        assertNull(viewModel.uiState.value.error)
        gate.complete(Unit)
    }

    @Test
    fun `GIVEN the sign up screen WHEN opening the sign in THEN it replaces the current screen`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.openSignIn()

            val event = assertIs<SignUpPasswordUiEvent.NavigateTo>(awaitItem())
            assertEquals(NavigationModel(SignInNavKey, NavigationMode.REMOVE_CURRENT_SCREEN), event.navigationModel)
        }
    }
}
