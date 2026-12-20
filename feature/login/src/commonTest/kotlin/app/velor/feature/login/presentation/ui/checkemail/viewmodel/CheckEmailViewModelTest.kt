package app.velor.feature.login.presentation.ui.checkemail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.ConfirmEmailVerifiedUseCase
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResendEmailVerificationUseCase
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.CheckEmailScreenAnalytic
import app.velor.feature.login.presentation.message.LoginMessage
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class CheckEmailViewModelTest : BaseTest() {

    private val email = "ana@email.com"
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<LoginMessage>()
    private val authState = MutableStateFlow<AuthState>(
        AuthState.SignedIn(
            AuthUser(
                userId = "user-1",
                email = email,
                displayName = "Ana",
                emailVerified = false,
                providers = listOf(AuthProvider.PASSWORD),
            )
        )
    )

    private fun viewModel(): CheckEmailViewModel {
        every { auth.authState } returns authState
        return CheckEmailViewModel(
            analyticSender = analyticSender,
            observeAuthStateUseCase = ObserveAuthStateUseCase(auth),
            confirmEmailVerifiedUseCase = ConfirmEmailVerifiedUseCase(auth),
            resendEmailVerificationUseCase = ResendEmailVerificationUseCase(auth),
            signOutUseCase = SignOutUseCase(auth),
            invalidateSessionUseCase = InvalidateSessionUseCase(auth),
            syncAccountBestEffortUseCase = SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts)),
            messenger = messenger,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, CheckEmailScreenAnalytic),
        )
    }

    private fun TestScope.passTime(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }

    @Test
    fun `GIVEN the screen was just opened WHEN reading the state THEN resending is released`() {
        val viewModel = viewModel()

        assertEquals(0, viewModel.uiState.value.resendSeconds)
        assertEquals(email, viewModel.uiState.value.email)
        assertFalse(viewModel.uiState.value.isBusy)
    }

    @Test
    fun `GIVEN a released button WHEN resending succeeds THEN the countdown starts and the confirmation is shown`() =
        runTest {
            val viewModel = viewModel()

            viewModel.resend()

            assertEquals(listOf(LoginMessage.VerificationResent(email)), messenger.shown.map { it.message })
            assertEquals(60, viewModel.uiState.value.resendSeconds)
            assertFalse(viewModel.uiState.value.isResending)
        }

    @Test
    fun `GIVEN a running countdown WHEN the time passes THEN it releases the button again`() = runTest {
        val viewModel = viewModel()
        viewModel.resend()

        passTime(59)
        assertEquals(1, viewModel.uiState.value.resendSeconds)

        passTime(1)
        assertEquals(0, viewModel.uiState.value.resendSeconds)

        viewModel.resend()
        assertEquals(60, viewModel.uiState.value.resendSeconds)
        verifySuspend(VerifyMode.exactly(2)) { auth.resendVerification() }
    }

    @Test
    fun `GIVEN a running countdown WHEN tapping resend THEN nothing is sent`() = runTest {
        val viewModel = viewModel()
        viewModel.resend()
        passTime(10)

        viewModel.resend()

        assertEquals(50, viewModel.uiState.value.resendSeconds)
        verifySuspend(VerifyMode.exactly(1)) { auth.resendVerification() }
    }

    @Test
    fun `GIVEN the server limit with a wait time WHEN resending THEN the countdown follows the server`() = runTest {
        everySuspend { auth.resendVerification() } throws AuthError.TooManyRequests(retryAfterSeconds = 30)
        val viewModel = viewModel()

        viewModel.resend()

        assertEquals(listOf(LoginMessage.TooManyRequestsWait(30)), messenger.shown.map { it.message })
        assertEquals(30, viewModel.uiState.value.resendSeconds)
        passTime(30)
        assertEquals(0, viewModel.uiState.value.resendSeconds)
    }

    @Test
    fun `GIVEN the server limit without a wait time WHEN resending THEN the default countdown starts`() = runTest {
        everySuspend { auth.resendVerification() } throws AuthError.TooManyRequests(retryAfterSeconds = null)
        val viewModel = viewModel()

        viewModel.resend()

        assertEquals(listOf(LoginMessage.TooManyRequests), messenger.shown.map { it.message })
        assertEquals(60, viewModel.uiState.value.resendSeconds)
    }

    @Test
    fun `GIVEN a common failure WHEN resending THEN there is no countdown and the button stays released`() = runTest {
        everySuspend { auth.resendVerification() } throws AuthError.Network()
        val viewModel = viewModel()

        viewModel.resend()

        assertEquals(listOf(LoginMessage.NetworkError), messenger.shown.map { it.message })
        assertEquals(0, viewModel.uiState.value.resendSeconds)
        assertFalse(viewModel.uiState.value.isResending)

        viewModel.resend()
        verifySuspend(VerifyMode.exactly(2)) { auth.resendVerification() }
    }

    @Test
    fun `GIVEN a rejected session WHEN resending THEN the session is cleared without a countdown or a toast`() =
        runTest {
            everySuspend { auth.resendVerification() } throws AuthError.InvalidSession()
            val viewModel = viewModel()

            viewModel.resend()

            assertTrue(messenger.shown.isEmpty())
            assertEquals(0, viewModel.uiState.value.resendSeconds)
            assertFalse(viewModel.uiState.value.isResending)
            verifySuspend(VerifyMode.exactly(1)) { auth.invalidateSession() }
        }

    @Test
    fun `GIVEN an unexpected failure WHEN resending THEN the generic message is shown`() = runTest {
        everySuspend { auth.resendVerification() } throws IllegalStateException("broken")
        val viewModel = viewModel()

        viewModel.resend()

        assertEquals(listOf(LoginMessage.UnknownError), messenger.shown.map { it.message })
    }
}
