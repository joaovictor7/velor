package app.velor.feature.settings.presentation.ui.settings.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.domain.enums.BuildType
import app.velor.core.domain.enums.Flavor
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.model.buildconfig.BuildConfigModel
import app.velor.core.domain.provider.BuildConfigProvider
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.router.interfaces.SettingsEntryProvider
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.model.SettingsEntry
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navkey.login.DevServerNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.SettingsScreenAnalytic
import app.velor.feature.settings.resources.Res
import app.velor.feature.settings.resources.settings_version
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import dev.mokkery.verify.VerifyMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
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

    private val preferences = FakePreferences()
    private val authRepository = mock<AuthRepository>(MockMode.autoUnit)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(
        devServerAllowed: Boolean = false,
        entryProviders: List<SettingsEntryProvider> = emptyList(),
    ) = SettingsViewModel(
        analyticSender = analyticSender,
        appPreferencesRepository = preferences,
        buildConfigProvider = object : BuildConfigProvider {
            override val buildConfig = BuildConfigModel(
                applicationId = "app.velor",
                versionName = "1.2.3",
                versionCode = 45,
                buildType = BuildType.RELEASE,
                flavor = Flavor.DEVELOP,
                platform = "test",
                osVersion = "1",
            )
        },
        bffEndpointRepository = mock<BffEndpointRepository> { every { isOverrideAllowed } returns devServerAllowed },
        signOutUseCase = SignOutUseCase(authRepository),
        entryProviders = entryProviders,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, SettingsScreenAnalytic),
    )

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
}
