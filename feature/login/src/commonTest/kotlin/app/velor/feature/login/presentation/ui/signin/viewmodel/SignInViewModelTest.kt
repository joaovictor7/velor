package app.velor.feature.login.presentation.ui.signin.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.model.auth.AuthError
import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.testing.repository.FakeKeepSignedInRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

class SignInViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val health = mock<BffHealthRepository> { everySuspend { check(any()) } returns BffHealthResult.Ok }
    private val warmUpServer = WarmUpServerUseCase(health, CoroutineScope(Dispatchers.Unconfined))
    private val noticeRepository = mock<AccountNoticeRepository>()
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<LoginMessage>()
    private var keepSignedIn = FakeKeepSignedInRepository()

    private fun viewModel(notices: AccountNotices): SignInViewModel {
        everySuspend { noticeRepository.get() } returns notices
        return SignInViewModel(
            analyticSender = analyticSender,
            signInUseCase = SignInUseCase(auth, SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts))),
            sendPasswordResetUseCase = SendPasswordResetUseCase(auth),
            accountNotices = noticeRepository,
            messenger = messenger,
            warmUpServer = warmUpServer,
            keepSignedInRepository = keepSignedIn,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, SignInScreenAnalytic),
        )
    }

    @Test
    fun `GIVEN the session is kept by the app WHEN opening THEN keeping signed in is not offered`() {
        val viewModel = viewModel(AccountNotices())

        assertFalse(viewModel.uiState.value.keepSignedInAvailable)
    }

    @Test
    fun `GIVEN the option is available WHEN checking and unchecking it THEN the repository and the state follow`() {
        keepSignedIn = FakeKeepSignedInRepository(isAvailable = true)
        val viewModel = viewModel(AccountNotices())

        assertTrue(viewModel.uiState.value.keepSignedInAvailable)
        assertFalse(viewModel.uiState.value.keepSignedIn)

        SignInIntent.SetKeepSignedIn(true).execute(viewModel)

        assertTrue(keepSignedIn.keepSignedIn.value)
        assertTrue(viewModel.uiState.value.keepSignedIn)

        SignInIntent.SetKeepSignedIn(false).execute(viewModel)

        assertFalse(keepSignedIn.keepSignedIn.value)
        assertFalse(viewModel.uiState.value.keepSignedIn)
    }

    @Test
    fun `GIVEN the option is available WHEN it changes or locks elsewhere THEN the state follows`() {
        keepSignedIn = FakeKeepSignedInRepository(isAvailable = true)
        val viewModel = viewModel(AccountNotices())

        keepSignedIn.setKeepSignedIn(true)
        keepSignedIn.setLocked(true)

        assertTrue(viewModel.uiState.value.keepSignedIn)
        assertTrue(viewModel.uiState.value.keepSignedInLocked)

        keepSignedIn.setLocked(false)

        assertFalse(viewModel.uiState.value.keepSignedInLocked)
    }

    @Test
    fun `GIVEN the account was deleted WHEN opening THEN the account gone notice is shown`() {
        val viewModel = viewModel(AccountNotices(accountGone = true))

        assertEquals(SignInNotice.AccountGone, viewModel.uiState.value.notice)
    }

    @Test
    fun `GIVEN the account was deleted and the password changed WHEN opening THEN the account gone notice wins`() {
        val viewModel = viewModel(AccountNotices(accountGone = true, passwordChanged = true))

        assertEquals(SignInNotice.AccountGone, viewModel.uiState.value.notice)
    }

    @Test
    fun `GIVEN no notice WHEN opening THEN nothing is shown`() {
        val viewModel = viewModel(AccountNotices())

        assertNull(viewModel.uiState.value.notice)
    }

    @Test
    fun `GIVEN an invalid email WHEN asking for a reset THEN the message asks for the email and nothing is sent`() {
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("not-an-email")

        assertEquals(listOf(LoginMessage.EnterEmail), messenger.shown.map { it.message })
        verifySuspend(VerifyMode.not) { auth.sendPasswordReset(any()) }
    }

    @Test
    fun `GIVEN a valid email WHEN asking for a reset THEN the confirmation names the trimmed email`() {
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword(" ana@email.com ")

        assertEquals(listOf(LoginMessage.ResetSent("ana@email.com")), messenger.shown.map { it.message })
        verifySuspend { auth.sendPasswordReset("ana@email.com") }
    }

    @Test
    fun `GIVEN no connection WHEN asking for a reset THEN the network message is shown`() {
        everySuspend { auth.sendPasswordReset(any()) } throws AuthError.Network()
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("ana@email.com")

        assertEquals(listOf(LoginMessage.NetworkError), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN another failure WHEN asking for a reset THEN the generic message is shown`() {
        everySuspend { auth.sendPasswordReset(any()) } throws AuthError.Unknown(null)
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("ana@email.com")

        assertEquals(listOf(LoginMessage.UnknownError), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a reset being sent WHEN it succeeds THEN the progress stops`() {
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.sendPasswordReset(any()) } calls { gate.await() }
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("ana@email.com")
        assertTrue(viewModel.uiState.value.isSendingReset)
        assertFalse(viewModel.uiState.value.isLoading)
        gate.complete(Unit)

        assertFalse(viewModel.uiState.value.isSendingReset)
    }

    @Test
    fun `GIVEN a reset being sent WHEN it fails THEN the progress stops`() {
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.sendPasswordReset(any()) } calls { gate.await() }
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("ana@email.com")
        gate.completeExceptionally(AuthError.Network())

        assertFalse(viewModel.uiState.value.isSendingReset)
    }

    @Test
    fun `GIVEN a reset being sent WHEN asking again or signing in THEN both are ignored`() {
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.sendPasswordReset(any()) } calls { gate.await() }
        val viewModel = viewModel(AccountNotices())

        viewModel.forgotPassword("ana@email.com")
        viewModel.forgotPassword("ana@email.com")
        viewModel.signIn("ana@email.com", "password-123")

        verifySuspend(VerifyMode.exactly(1)) { auth.sendPasswordReset(any()) }
        verifySuspend(VerifyMode.not) { auth.signIn(any(), any()) }
        gate.complete(Unit)
    }

    @Test
    fun `GIVEN wrong credentials WHEN signing in THEN the field shows the error and no message is sent`() {
        everySuspend { auth.signIn(any(), any()) } throws AuthError.InvalidCredentials()
        val viewModel = viewModel(AccountNotices())

        viewModel.signIn("ana@email.com", "password-123")

        assertEquals(SignInError.InvalidCredentials, viewModel.uiState.value.error)
        assertEquals(emptyList(), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a server failure WHEN signing in THEN only a message is shown`() {
        val failures = listOf(
            AuthError.Network() to LoginMessage.NetworkError,
            AuthError.ServiceUnavailable() to LoginMessage.ServiceUnavailable,
            AuthError.EndpointNotConfigured() to LoginMessage.EndpointNotConfigured,
            AuthError.TooManyRequests(retryAfterSeconds = 30) to LoginMessage.TooManyRequestsWait(30),
            AuthError.TooManyRequests(retryAfterSeconds = null) to LoginMessage.TooManyRequests,
            AuthError.Unknown(null) to LoginMessage.UnknownError,
        )
        val viewModel = viewModel(AccountNotices())

        failures.forEach { (failure, _) ->
            everySuspend { auth.signIn(any(), any()) } throws failure
            viewModel.signIn("ana@email.com", "password-123")

            assertNull(viewModel.uiState.value.error)
        }

        assertEquals(failures.map { it.second }, messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a field error WHEN asking for a reset THEN the error is cleared`() {
        everySuspend { auth.signIn(any(), any()) } throws AuthError.InvalidCredentials()
        val viewModel = viewModel(AccountNotices())
        viewModel.signIn("ana@email.com", "password-123")

        viewModel.forgotPassword("ana@email.com")

        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `GIVEN a field error WHEN signing in again THEN the error is cleared`() {
        everySuspend { auth.signIn(any(), any()) } throws AuthError.InvalidCredentials()
        val viewModel = viewModel(AccountNotices())
        viewModel.signIn("ana@email.com", "password-123")
        val gate = CompletableDeferred<Unit>()
        everySuspend { auth.signIn(any(), any()) } calls { gate.await() }

        viewModel.signIn("ana@email.com", "password-456")

        assertNull(viewModel.uiState.value.error)
        gate.complete(Unit)
    }

    @Test
    fun `GIVEN changes lost with the session WHEN opening THEN their number is shown`() {
        val viewModel = viewModel(AccountNotices(unsentChanges = 3))

        assertEquals(3, viewModel.uiState.value.unsentChanges)
    }
}
