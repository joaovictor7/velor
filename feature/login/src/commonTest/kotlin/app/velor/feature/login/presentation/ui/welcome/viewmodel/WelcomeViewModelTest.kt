package app.velor.feature.login.presentation.ui.welcome.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.SignInNavKey
import app.velor.core.router.navkey.login.SignUpNameNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.WelcomeScreenAnalytic
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class WelcomeViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val endpoint = mock<BffEndpointRepository>()

    private fun viewModel(overrideAllowed: Boolean = true): WelcomeViewModel {
        every { endpoint.isOverrideAllowed } returns overrideAllowed
        return WelcomeViewModel(
            analyticSender = analyticSender,
            bffEndpointRepository = endpoint,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, WelcomeScreenAnalytic),
        )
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
}
