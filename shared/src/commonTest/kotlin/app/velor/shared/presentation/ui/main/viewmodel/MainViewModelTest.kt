package app.velor.shared.presentation.ui.main.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.router.navkey.login.UnavailableNavKey
import androidx.navigation3.runtime.NavKey
import app.cash.turbine.test
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.filter
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.LedgerFilter
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.domain.finance.model.AlertTarget
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.ObserveAuthStateUseCase
import app.velor.core.auth.usecase.ResolveStartDestinationUseCase
import app.velor.core.designsystem.component.toast.ToastCenter
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.auth.AuthProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.SystemBarsThemeRepository
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.login.CheckEmailNavKey
import app.velor.core.router.navkey.login.WelcomeNavKey
import app.velor.core.router.navkey.root.RootNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.domain.finance.sync.SyncTrigger
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.shared.analytic.screen.MainScreenAnalytic
import app.velor.shared.domain.usecase.GetAppThemeUseCase
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MainViewModelTest : BaseTest() {

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val auth = mock<AuthRepository>(MockMode.autoUnit)
    private val endpoint = mock<BffEndpointRepository>()
    private val preferences = mock<AppPreferencesRepository>()
    private val systemBars = mock<SystemBarsThemeRepository>()
    private val toastCenter = ToastCenter(scope = CoroutineScope(SupervisorJob()))
    private val authState = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val newSyncData = MutableSharedFlow<Unit>()
    private var message: suspend () -> String = { "updated" }
    private val tapped = MutableSharedFlow<AlertTarget>(replay = 1)
    private val shown = mutableListOf<AlertTarget>()
    private var replans = 0
    private var replan: suspend () -> Unit = {}

    private fun user(userId: String = "user-1", emailVerified: Boolean = true) = AuthState.SignedIn(
        AuthUser(
            userId = userId,
            email = "ana@email.com",
            displayName = "Ana",
            emailVerified = emailVerified,
            providers = listOf(AuthProvider.PASSWORD),
        )
    )

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()): MainViewModel {
        every { auth.authState } returns authState
        everySuspend { endpoint.getBaseUrl() } returns "https://bff.velor.app"
        every { preferences.theme } returns flowOf(Theme.AUTO)
        every { preferences.hideValues } returns flowOf(true)
        every { systemBars.getStatusBarsTheme() } returns flowOf(null)
        return MainViewModel(
            getAppThemeUseCase = GetAppThemeUseCase(preferences, systemBars),
            appPreferencesRepository = preferences,
            resolveStartDestinationUseCase = ResolveStartDestinationUseCase(auth, endpoint),
            observeAuthStateUseCase = ObserveAuthStateUseCase(auth),
            toastCenter = toastCenter,
            financeClock = FakeFinanceClock(),
            syncTrigger = mock<SyncTrigger>(MockMode.autoUnit),
            navGraphs = emptyList(),
            asyncTaskUtils = AsyncTaskUtils(analyticSender, MainScreenAnalytic),
            savedState = savedState,
            newSyncData = newSyncData,
            dataUpdatedMessage = { message() },
            followAlertTaps = { canShow -> tapped.filter { canShow(it) }.onEach { shown += it } },
            replanAlerts = { replans++; replan() },
        )
    }

    private fun navigateTo(navKey: NavKey) =
        MainUiEvent.NavigateTo(NavigationModel(navKey, NavigationMode.REMOVE_ALL_SCREENS_STACK))

    @Test
    fun `GIVEN no session WHEN opening THEN the first screen is the welcome`() = runTest {
        authState.value = AuthState.SignedOut
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(WelcomeNavKey), awaitItem())
        }
        assertEquals(WelcomeNavKey, viewModel.uiState.value.firstNavKey)
        assertFalse(viewModel.uiState.value.showSplashScreen)
    }

    @Test
    fun `GIVEN a verified session WHEN opening THEN the first screen is the root`() = runTest {
        authState.value = user()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
        }
        assertEquals(RootNavKey, viewModel.uiState.value.firstNavKey)
    }

    @Test
    fun `GIVEN a session with the e-mail pending WHEN opening THEN the first screen is the e-mail check`() = runTest {
        authState.value = user(emailVerified = false)
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(CheckEmailNavKey), awaitItem())
        }
        assertEquals(CheckEmailNavKey, viewModel.uiState.value.firstNavKey)
    }

    @Test
    fun `GIVEN a session still being restored WHEN opening THEN the splash stays until it is known`() = runTest {
        authState.value = AuthState.Loading
        val viewModel = viewModel()

        assertNull(viewModel.uiState.value.firstNavKey)
        assertTrue(viewModel.uiState.value.showSplashScreen)

        viewModel.uiEvent.test {
            authState.value = user()

            assertEquals(navigateTo(RootNavKey), awaitItem())
        }
        assertEquals(RootNavKey, viewModel.uiState.value.firstNavKey)
    }

    @Test
    fun `GIVEN an e-mail pending WHEN it is confirmed THEN the app goes to the root`() = runTest {
        authState.value = user(emailVerified = false)
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(CheckEmailNavKey), awaitItem())

            authState.value = user(emailVerified = true)

            assertEquals(navigateTo(RootNavKey), awaitItem())
        }
    }

    @Test
    fun `GIVEN a toast on screen WHEN the same user is updated THEN the toast stays`() = runTest {
        authState.value = user()
        val viewModel = viewModel()
        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())

            toastCenter.show("saved")
            authState.value = user(emailVerified = true)

            assertEquals("saved", toastCenter.state.current?.message)
            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN a toast on screen WHEN another user takes the session THEN the toast is cleared`() = runTest {
        authState.value = user("user-1")
        val viewModel = viewModel()
        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            toastCenter.show("saved")

            authState.value = user("user-2")

            assertNull(toastCenter.state.current)
            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN a signed in user WHEN the session falls THEN the welcome opens and the toast is cleared`() = runTest {
        authState.value = user()
        val viewModel = viewModel()
        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            toastCenter.show("saved")

            authState.value = AuthState.SignedOut

            assertEquals(navigateTo(WelcomeNavKey), awaitItem())
            assertNull(toastCenter.state.current)
        }
    }

    @Test
    fun `GIVEN an unavailable session WHEN opening THEN the first screen is the unavailable one`() = runTest {
        authState.value = AuthState.Unavailable
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(UnavailableNavKey), awaitItem())
        }
        assertEquals(UnavailableNavKey, viewModel.uiState.value.firstNavKey)
    }

    @Test
    fun `GIVEN the unavailable screen WHEN the session is restored THEN the app goes to the root`() = runTest {
        authState.value = AuthState.Unavailable
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(UnavailableNavKey), awaitItem())
            authState.value = AuthState.Loading
            authState.value = user()
            assertEquals(navigateTo(RootNavKey), awaitItem())
        }
    }

    @Test
    fun `GIVEN the state of the same user WHEN the app is recreated THEN the restored screens are resumed`() = runTest {
        authState.value = user()

        viewModel(SavedStateHandle(mapOf("session_user_id" to "user-1"))).uiEvent.test {
            assertEquals(MainUiEvent.Resume(RootNavKey), awaitItem())
        }
    }

    @Test
    fun `GIVEN the state of another user WHEN the app is recreated THEN the restored screens are dropped`() = runTest {
        authState.value = user("user-2")

        viewModel(SavedStateHandle(mapOf("session_user_id" to "user-1"))).uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
        }
    }

    @Test
    fun `GIVEN a session that ended WHEN the app is recreated THEN the welcome replaces the restored screens`() =
        runTest {
            authState.value = AuthState.SignedOut

            viewModel(SavedStateHandle(mapOf("session_user_id" to "user-1"))).uiEvent.test {
                assertEquals(navigateTo(WelcomeNavKey), awaitItem())
            }
        }

    @Test
    fun `GIVEN new data from the synchronization WHEN it arrives THEN the toast shows`() = runTest {
        viewModel()

        newSyncData.emit(Unit)

        assertEquals("updated", toastCenter.state.current?.message)
    }

    @Test
    fun `GIVEN the synchronization screen open WHEN new data arrives THEN nothing shows even later`() = runTest {
        val viewModel = viewModel()
        viewModel.executeIntent(MainIntent.SyncScreenVisibilityChanged(true))

        newSyncData.emit(Unit)
        viewModel.executeIntent(MainIntent.SyncScreenVisibilityChanged(false))

        assertNull(toastCenter.state.current)
    }

    @Test
    fun `GIVEN a toast on screen WHEN new data arrives twice THEN one toast shows after it`() = runTest {
        viewModel()
        toastCenter.show("saved")

        newSyncData.emit(Unit)
        newSyncData.emit(Unit)
        assertEquals("saved", toastCenter.state.current?.message)
        toastCenter.state.clear()
        assertEquals("updated", toastCenter.state.current?.message)
        toastCenter.state.clear()

        assertNull(toastCenter.state.current)
    }

    @Test
    fun `GIVEN a message that fails to load WHEN new data arrives again THEN the next one shows`() = runTest {
        message = { error("resources") }
        viewModel()
        newSyncData.emit(Unit)
        assertNull(toastCenter.state.current)

        message = { "updated" }
        newSyncData.emit(Unit)

        assertEquals("updated", toastCenter.state.current?.message)
    }

    @Test
    fun `GIVEN a tapped alert WHEN the root is shown THEN each target opens above it`() = runTest {
        authState.value = user()
        val cases = listOf(
            AlertTarget.Entry("t1") to
                MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, TransactionDetailNavKey("t1")),
            AlertTarget.Account("card") to
                MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, AccountDetailNavKey("card")),
            AlertTarget.ToResolve to
                MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, LedgerNavKey(filter = LedgerFilter.TO_RESOLVE)),
            AlertTarget.Ledger to MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, LedgerNavKey()),
        )
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            cases.forEach { (target, event) ->
                tapped.emit(target)
                assertEquals(event, awaitItem())
            }
        }
    }

    @Test
    fun `GIVEN a tapped alert without session WHEN the user signs in THEN the target opens after the root`() = runTest {
        authState.value = AuthState.SignedOut
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(WelcomeNavKey), awaitItem())
            tapped.emit(AlertTarget.Entry("t1"))
            expectNoEvents()

            authState.value = user()

            assertEquals(navigateTo(RootNavKey), awaitItem())
            assertEquals(
                MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, TransactionDetailNavKey("t1")),
                awaitItem(),
            )
        }
    }

    @Test
    fun `GIVEN no form open WHEN the tapped alert leads to the accounts THEN the tab opens`() = runTest {
        authState.value = user()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            tapped.emit(AlertTarget.Accounts)
            expectNoEvents()
            assertTrue(shown.isEmpty())

            viewModel.executeIntent(MainIntent.OngoingWorkVisibilityChanged(false))

            assertEquals(MainUiEvent.OpenAboveRoot(RootTabSlot.ACCOUNTS), awaitItem())
        }
    }

    @Test
    fun `GIVEN a form open WHEN the tapped alert leads to the accounts THEN nothing leaves the form`() = runTest {
        authState.value = user()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            viewModel.executeIntent(MainIntent.OngoingWorkVisibilityChanged(true))
            tapped.emit(AlertTarget.Accounts)
            viewModel.executeIntent(MainIntent.OngoingWorkVisibilityChanged(false))

            expectNoEvents()
            assertTrue(shown.isEmpty())
        }
    }

    @Test
    fun `GIVEN a form open WHEN the tapped alert leads to an entry THEN it opens over the form`() = runTest {
        authState.value = user()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            assertEquals(navigateTo(RootNavKey), awaitItem())
            viewModel.executeIntent(MainIntent.OngoingWorkVisibilityChanged(true))
            tapped.emit(AlertTarget.Entry("t1"))

            assertEquals(
                MainUiEvent.OpenAboveRoot(RootTabSlot.HOME, TransactionDetailNavKey("t1")),
                awaitItem(),
            )
        }
    }

    @Test
    fun `GIVEN the permission granted WHEN told once THEN the alerts are planned once even after a failure`() = runTest {
        replan = { error("storage") }
        val viewModel = viewModel()

        viewModel.executeIntent(MainIntent.NotificationsGranted)
        assertEquals(1, replans)
        replan = {}
        viewModel.executeIntent(MainIntent.NotificationsGranted)

        assertEquals(2, replans)
    }
}
