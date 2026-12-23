package app.velor.feature.login.presentation.ui.signupname.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.WarmUpServerUseCase
import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.SignUpPasswordNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.SignUpNameScreenAnalytic
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class SignUpNameViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val health = mock<BffHealthRepository> { everySuspend { check(any()) } returns BffHealthResult.Ok }
    private val warmUpServer = WarmUpServerUseCase(health, CoroutineScope(Dispatchers.Unconfined))

    private fun viewModel() = SignUpNameViewModel(
        analyticSender = analyticSender,
        warmUpServer = warmUpServer,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, SignUpNameScreenAnalytic),
    )

    @Test
    fun `GIVEN a valid name and email WHEN continuing THEN the password step gets them trimmed`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.continueToPassword(" Ana Silva ", " ana@email.com ")

            val event = assertIs<SignUpNameUiEvent.NavigateTo>(awaitItem())
            assertEquals(NavigationModel(SignUpPasswordNavKey("Ana Silva", "ana@email.com")), event.navigationModel)
        }
    }

    @Test
    fun `GIVEN an invalid email WHEN continuing THEN nothing happens`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.continueToPassword("Ana Silva", "not-an-email")

            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN a blank name WHEN continuing THEN nothing happens`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.continueToPassword("   ", "ana@email.com")

            expectNoEvents()
        }
    }
}
