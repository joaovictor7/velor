package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.cash.turbine.test
import app.velor.core.router.navkey.settings.NotificationSettingsNavKey
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakePrincipalCurrencyRepository
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.feature.settings.presentation.message.SettingsMessage
import app.velor.feature.settings.presentation.model.SyncStatusUi
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_version
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import dev.mokkery.verify.VerifyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.feature.settings.presentation.model.SignOutBlock
import app.velor.feature.settings.presentation.model.SignOutError
import app.velor.feature.settings.presentation.model.SignOutPrompt
import kotlin.test.assertNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsViewModelTest : BaseTest() {

    private class FakePreferences : AppPreferencesRepository {
        override val theme = MutableStateFlow(Theme.AUTO)
        override val hideValues = MutableStateFlow(false)

        override suspend fun setTheme(theme: Theme) {
            this.theme.value = theme
        }

        override suspend fun setHideValues(hidden: Boolean) {
            hideValues.value = hidden
        }
    }

    private class FailingPrincipalCurrency : PrincipalCurrencyRepository {
        override fun observe(): Flow<String> = MutableStateFlow("BRL")

        override suspend fun set(currency: String) = error("storage failed")

        override suspend fun clearOf(userId: String) = error("storage failed")
    }

    private val preferences = FakePreferences()
    private val principal = FakePrincipalCurrencyRepository()
    private val messenger = RecordingMessenger<SettingsMessage>()
    private val authRepository = mock<AuthRepository>(MockMode.autoUnit)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(
        devServerAllowed: Boolean = false,
        entryProviders: List<SettingsEntryProvider> = emptyList(),
        principalCurrency: PrincipalCurrencyRepository = principal,
        syncStatus: Flow<SyncStatusUi> = emptyFlow(),
        runSync: suspend () -> SyncOutcome = { SyncOutcome.Completed(emptyList()) },
        online: Boolean = true,
        dataOnDevice: Boolean = true,
        alertsSupported: Boolean = false,
    ) = SettingsViewModel(
        analyticSender = analyticSender,
        appPreferencesRepository = preferences,
        buildConfigProvider = object : BuildConfigProvider {
            override val buildConfig = BuildConfigModel(
                versionName = "1.2.3",
                versionCode = 45,
                buildType = BuildType.RELEASE,
                flavor = Flavor.DEVELOP,
                platform = "test",
                osVersion = "1",
            )
        },
        bffEndpointRepository = mock { every { isOverrideAllowed } returns devServerAllowed },
        principalCurrency = principalCurrency,
        messenger = messenger,
        signOutUseCase = SignOutUseCase(authRepository),
        entryProviders = entryProviders,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, SettingsScreenAnalytic),
        syncStatus = syncStatus,
        runSync = runSync,
        isOnline = { online },
        dataOnDevice = dataOnDevice,
        alertsSupported = alertsSupported,
    )

    private fun pending(count: Int = 2, phase: SyncPhase = SyncPhase.Pending) =
        MutableStateFlow(SyncStatusUi(phase, failure = null, sendable = count, lastSync = null, attention = false))

    @Test
    fun `GIVEN data kept only in memory WHEN created THEN the state says it is not on the device`() {
        assertFalse(viewModel(dataOnDevice = false).uiState.value.dataOnDevice)
    }

    @Test
    fun `GIVEN only refused rows on the web WHEN asking to sign out THEN it says they are lost and cannot sync`() {
        var runs = 0
        val status = pending(count = 0).apply { value = value.copy(unsendable = 2) }
        val viewModel = viewModel(
            syncStatus = status,
            runSync = { runs++; SyncOutcome.Completed(emptyList()) },
            dataOnDevice = false,
        )

        viewModel.requestSignOut()
        viewModel.syncAndSignOut()

        assertEquals(SignOutPrompt(pending = 2, refusedOnly = true), viewModel.uiState.value.signOutPrompt)
        assertEquals(0, runs)
    }

    @Test
    fun `GIVEN stored preferences WHEN created THEN the state shows them and the version`() {
        preferences.theme.value = Theme.DARK
        preferences.hideValues.value = true

        val state = viewModel().uiState.value

        assertEquals(Theme.DARK, state.theme)
        assertTrue(state.hideValues)
        assertEquals("1.2.3", state.versionName)
        assertEquals(45, state.versionCode)
    }

    @Test
    fun `GIVEN the settings WHEN changing theme and privacy THEN both are saved and reflected`() {
        val viewModel = viewModel()

        viewModel.setTheme(Theme.LIGHT)
        viewModel.setHideValues(true)

        assertEquals(Theme.LIGHT, preferences.theme.value)
        assertTrue(preferences.hideValues.value)
        assertEquals(Theme.LIGHT, viewModel.uiState.value.theme)
        assertTrue(viewModel.uiState.value.hideValues)
    }

    @Test
    fun `GIVEN the sign out confirmation WHEN dismissed THEN the session stays`() = runTest {
        val viewModel = viewModel()

        viewModel.requestSignOut()
        assertTrue(viewModel.uiState.value.signOutConfirmVisible)
        viewModel.dismissSignOut()

        assertFalse(viewModel.uiState.value.signOutConfirmVisible)
        verifySuspend(VerifyMode.not) { authRepository.signOut() }
    }

    @Test
    fun `GIVEN the sign out confirmation WHEN confirmed THEN signs out and closes it`() = runTest {
        val viewModel = viewModel()

        viewModel.requestSignOut()
        viewModel.confirmSignOut()

        assertFalse(viewModel.uiState.value.signOutConfirmVisible)
        verifySuspend { authRepository.signOut() }
    }

    @Test
    fun `GIVEN a build that allows the dev server WHEN opening it THEN navigates to it`() = runTest {
        val viewModel = viewModel(devServerAllowed = true)

        assertTrue(viewModel.uiState.value.showDevServer)
        viewModel.uiEvent.test {
            viewModel.openDevServer()
            assertEquals(SettingsUiEvent.NavigateTo(NavigationModel(DevServerNavKey)), awaitItem())
        }
    }

    @Test
    fun `GIVEN a build without the dev server WHEN opening it THEN nothing happens`() = runTest {
        val viewModel = viewModel(devServerAllowed = false)

        assertFalse(viewModel.uiState.value.showDevServer)
        viewModel.uiEvent.test {
            viewModel.openDevServer()
            expectNoEvents()
        }
    }

    private fun provider(vararg entries: SettingsEntry) = object : SettingsEntryProvider {
        override val entries = entries.toList()
    }

    @Test
    fun `GIVEN entries from two features WHEN created THEN they are listed by order and each opens its screen`() =
        runTest {
            val first = SettingsEntry(Res.string.settings_version, DevServerNavKey, order = 1)
            val second = SettingsEntry(Res.string.settings_version, SettingsNavKey, order = 2)
            val viewModel = viewModel(entryProviders = listOf(provider(second), provider(first)))

            assertEquals(listOf(first, second), viewModel.uiState.value.entries)
            viewModel.uiEvent.test {
                viewModel.openEntry(SettingsNavKey)
                assertEquals(SettingsUiEvent.NavigateTo(NavigationModel(SettingsNavKey)), awaitItem())
            }
        }

    @Test
    fun `GIVEN a key that is not an entry WHEN opening it THEN nothing happens`() = runTest {
        val viewModel = viewModel(entryProviders = emptyList())

        viewModel.uiEvent.test {
            viewModel.openEntry(SettingsNavKey)
            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN a stored principal currency WHEN created THEN the state shows it`() {
        principal.current.value = "EUR"

        val state = viewModel().uiState.value

        assertEquals("EUR", state.principalCurrency)
    }

    @Test
    fun `GIVEN the currency list WHEN choosing another currency THEN it is saved at once and the list closes`() =
        runTest {
            val viewModel = viewModel()
            viewModel.setCurrencySheetVisible(true)
            assertTrue(viewModel.uiState.value.currencySheetVisible)

            viewModel.selectPrincipalCurrency("USD")

            assertEquals("USD", principal.current.value)
            assertEquals("USD", viewModel.uiState.value.principalCurrency)
            assertFalse(viewModel.uiState.value.currencySheetVisible)
            assertTrue(messenger.shown.isEmpty())
        }

    @Test
    fun `GIVEN a write that fails WHEN choosing a currency THEN a warning shows and the old one stays`() = runTest {
        val viewModel = viewModel(principalCurrency = FailingPrincipalCurrency())

        viewModel.selectPrincipalCurrency("USD")

        assertEquals("BRL", viewModel.uiState.value.principalCurrency)
        assertEquals(listOf(SettingsMessage.PrincipalCurrencyFailed), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a code that is not supported WHEN choosing it THEN nothing is written`() = runTest {
        val viewModel = viewModel()

        viewModel.selectPrincipalCurrency("JPY")

        assertEquals("BRL", principal.current.value)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN a sync status WHEN created THEN the state carries it and opening sync navigates`() = runTest {
        val status = SyncStatusUi(SyncPhase.Failed, failure = null, sendable = 2, lastSync = null, attention = true)
        val viewModel = viewModel(syncStatus = MutableStateFlow(status))

        assertEquals(status, viewModel.uiState.value.sync)
        viewModel.uiEvent.test {
            viewModel.openSync()
            assertEquals(SettingsUiEvent.NavigateTo(NavigationModel(SyncNavKey)), awaitItem())
        }
    }

    @Test
    fun `GIVEN no sync status WHEN created THEN there is no sync row and opening sync does nothing`() = runTest {
        val viewModel = viewModel()

        assertEquals(null, viewModel.uiState.value.sync)
        viewModel.uiEvent.test {
            viewModel.openSync()
            expectNoEvents()
        }
    }

    @Test
    fun `GIVEN changes to send WHEN asking to sign out THEN the pending prompt opens in place of the plain one`() =
        runTest {
            val viewModel = viewModel(syncStatus = pending(3), runSync = { SyncOutcome.Offline })

            viewModel.requestSignOut()

            val state = viewModel.uiState.value
            assertFalse(state.signOutConfirmVisible)
            assertEquals(SignOutPrompt(pending = 3), state.signOutPrompt)
        }

    @Test
    fun `GIVEN nothing to send WHEN asking to sign out THEN the plain confirmation opens`() = runTest {
        val viewModel = viewModel(syncStatus = pending(0, SyncPhase.Synced), runSync = { SyncOutcome.Offline })

        viewModel.requestSignOut()

        assertTrue(viewModel.uiState.value.signOutConfirmVisible)
        assertNull(viewModel.uiState.value.signOutPrompt)
    }

    @Test
    fun `GIVEN changes to send but no internet or an unconfirmed email WHEN asking THEN syncing to leave is blocked`() =
        runTest {
            val offline = viewModel(syncStatus = pending(), runSync = { SyncOutcome.Offline }, online = false)
            val unverified = viewModel(
                syncStatus = pending(phase = SyncPhase.EmailNotVerified),
                runSync = { SyncOutcome.EmailNotVerified },
            )

            offline.requestSignOut()
            unverified.requestSignOut()
            offline.syncAndSignOut()

            assertEquals(SignOutBlock.Offline, offline.uiState.value.signOutPrompt?.block)
            assertEquals(SignOutBlock.EmailNotVerified, unverified.uiState.value.signOutPrompt?.block)
            assertFalse(offline.uiState.value.signOutPrompt?.syncing == true)
            verifySuspend(VerifyMode.not) { authRepository.signOut() }
        }

    @Test
    fun `GIVEN the pending prompt WHEN the sync succeeds THEN it signs out`() = runTest {
        val viewModel = viewModel(syncStatus = pending(), runSync = { SyncOutcome.Completed(emptyList()) })

        viewModel.requestSignOut()
        viewModel.syncAndSignOut()

        assertNull(viewModel.uiState.value.signOutPrompt)
        verifySuspend { authRepository.signOut() }
    }

    @Test
    fun `GIVEN the pending prompt WHEN the sync fails THEN it stays with the reason and does not sign out`() = runTest {
        val viewModel = viewModel(syncStatus = pending(), runSync = { SyncOutcome.ServerError })

        viewModel.requestSignOut()
        viewModel.syncAndSignOut()

        val prompt = viewModel.uiState.value.signOutPrompt
        assertEquals(SignOutError.Server, prompt?.error)
        assertFalse(prompt?.syncing == true)
        verifySuspend(VerifyMode.not) { authRepository.signOut() }
    }

    @Test
    fun `GIVEN the pending prompt WHEN the sync finds no internet THEN the first option goes away`() = runTest {
        val viewModel = viewModel(syncStatus = pending(), runSync = { SyncOutcome.Offline })

        viewModel.requestSignOut()
        viewModel.syncAndSignOut()

        assertEquals(SignOutBlock.Offline, viewModel.uiState.value.signOutPrompt?.block)
        verifySuspend(VerifyMode.not) { authRepository.signOut() }
    }

    @Test
    fun `GIVEN the pending prompt WHEN signing out anyway THEN it signs out without syncing`() = runTest {
        var syncs = 0
        val viewModel = viewModel(syncStatus = pending(), runSync = { syncs++; SyncOutcome.Offline })

        viewModel.requestSignOut()
        viewModel.signOutAnyway()

        assertEquals(0, syncs)
        assertNull(viewModel.uiState.value.signOutPrompt)
        verifySuspend { authRepository.signOut() }
    }

    @Test
    fun `GIVEN the pending prompt WHEN cancelled THEN the session stays`() = runTest {
        val viewModel = viewModel(syncStatus = pending(), runSync = { SyncOutcome.Offline })

        viewModel.requestSignOut()
        viewModel.dismissSignOut()

        assertNull(viewModel.uiState.value.signOutPrompt)
        verifySuspend(VerifyMode.not) { authRepository.signOut() }
    }

    @Test
    fun `GIVEN a platform with alerts WHEN the notifications row is tapped THEN its screen opens`() = runTest {
        val viewModel = viewModel(alertsSupported = true)
        assertTrue(viewModel.uiState.value.alertsSupported)

        viewModel.uiEvent.test {
            viewModel.executeIntent(SettingsIntent.OpenNotifications)

            assertEquals(SettingsUiEvent.NavigateTo(NavigationModel(NotificationSettingsNavKey)), awaitItem())
        }
    }

    @Test
    fun `GIVEN a platform without alerts WHEN asked for notifications THEN the row is hidden and nothing opens`() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.alertsSupported)

            viewModel.uiEvent.test {
                viewModel.executeIntent(SettingsIntent.OpenNotifications)

                expectNoEvents()
            }
        }
}
