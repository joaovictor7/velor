package app.velor.feature.login.presentation.ui.signin.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SendPasswordResetUseCase
import app.velor.core.auth.usecase.SignInUseCase
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.auth.usecase.SyncAccountUseCase
import app.velor.core.domain.model.auth.AccountNotices
import app.velor.core.domain.repository.AccountNoticeRepository
import app.velor.core.domain.repository.AccountRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignInScreenAnalytic
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SignInViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val noticeRepository = mock<AccountNoticeRepository>()
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val accounts = mock<AccountRepository>(MockMode.autoUnit)

    private fun viewModel(notices: AccountNotices): SignInViewModel {
        everySuspend { noticeRepository.get() } returns notices
        return SignInViewModel(
            analyticSender = analyticSender,
            signInUseCase = SignInUseCase(auth, SyncAccountBestEffortUseCase(SyncAccountUseCase(accounts))),
            sendPasswordResetUseCase = SendPasswordResetUseCase(auth),
            accountNotices = noticeRepository,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, SignInScreenAnalytic),
        )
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
}
