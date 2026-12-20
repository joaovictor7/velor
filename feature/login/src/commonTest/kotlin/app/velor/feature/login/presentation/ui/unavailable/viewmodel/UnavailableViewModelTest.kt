package app.velor.feature.login.presentation.ui.unavailable.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.UnavailableScreenAnalytic
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.answering.throws
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UnavailableViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val endpoint = mock<BffEndpointRepository>()

    private fun viewModel(overrideAllowed: Boolean = true): UnavailableViewModel {
        every { endpoint.isOverrideAllowed } returns overrideAllowed
        every { auth.authState } returns MutableStateFlow<AuthState>(AuthState.SignedOut)
        return UnavailableViewModel(
            analyticSender = analyticSender,
            resolveStartDestinationUseCase = ResolveStartDestinationUseCase(auth, endpoint),
            bffEndpointRepository = endpoint,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, UnavailableScreenAnalytic),
        )
    }

    @Test
    fun `GIVEN the server is still missing WHEN retrying THEN the failure is shown and the screen stays`() = runTest {
        everySuspend { endpoint.getBaseUrl() } returns ""
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.retry()

            expectNoEvents()
        }
        assertTrue(viewModel.uiState.value.retryFailed)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `GIVEN the server is back WHEN retrying THEN the stack restarts at the resolved screen`() = runTest {
        everySuspend { endpoint.getBaseUrl() } returns "https://api.example.com"
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.retry()

            val event = assertIs<UnavailableUiEvent.NavigateTo>(awaitItem())
            assertEquals(
                NavigationModel(WelcomeNavKey, NavigationMode.REMOVE_ALL_SCREENS_STACK),
                event.navigationModel,
            )
        }
        assertFalse(viewModel.uiState.value.retryFailed)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `GIVEN the check throws WHEN retrying THEN the failure is shown and loading ends`() {
        everySuspend { endpoint.getBaseUrl() } throws IllegalStateException("broken")
        val viewModel = viewModel()

        viewModel.retry()

        assertTrue(viewModel.uiState.value.retryFailed)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `GIVEN the server override is allowed WHEN opening the dev server THEN it navigates there`() = runTest {
        val viewModel = viewModel(overrideAllowed = true)

        viewModel.uiEvent.test {
            viewModel.openDevServer()

            val event = assertIs<UnavailableUiEvent.NavigateTo>(awaitItem())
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
        assertFalse(viewModel.uiState.value.showDevServer)
    }
}
