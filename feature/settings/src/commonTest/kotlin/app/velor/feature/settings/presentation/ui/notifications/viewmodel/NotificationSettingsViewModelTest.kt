package app.velor.feature.settings.presentation.ui.notifications.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.NotificationSettingsScreenAnalytic
import app.velor.feature.settings.presentation.message.SettingsMessage
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest

class NotificationSettingsViewModelTest : BaseTest() {

    private class Preferences : AlertPreferencesRepository {
        override val preferences = MutableStateFlow(AlertPreferences())
        override val explanationShown = MutableStateFlow(false)
        val hours = mutableListOf<Int>()
        var fail = false

        override suspend fun markExplanationShown() = Unit

        override suspend fun setEnabled(type: AlertType, enabled: Boolean) {
            if (fail) error("disk")
            preferences.update {
                it.copy(disabledTypes = if (enabled) it.disabledTypes - type else it.disabledTypes + type)
            }
        }

        override suspend fun setHour(hour: Int) {
            if (fail) error("disk")
            hours += hour
            preferences.update { it.copy(hour = hour) }
        }
    }

    private val preferences = Preferences()
    private val messenger = RecordingMessenger<SettingsMessage>()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel() = NotificationSettingsViewModel(
        analyticSender,
        preferences,
        messenger,
        AsyncTaskUtils(analyticSender, NotificationSettingsScreenAnalytic),
    )

    private fun NotificationSettingsViewModel.toggle(type: AlertType, enabled: Boolean) =
        executeIntent(NotificationSettingsIntent.SetTypeEnabled(type, enabled))

    @Test
    fun `GIVEN the stored preferences WHEN a key is toggled THEN the state follows`() = runTest {
        val viewModel = viewModel()
        assertEquals(AlertPreferences(), viewModel.uiState.value.preferences)

        viewModel.toggle(AlertType.EXPECTED_INCOME, false)

        assertEquals(setOf(AlertType.EXPECTED_INCOME), viewModel.uiState.value.preferences?.disabledTypes)
        viewModel.toggle(AlertType.EXPECTED_INCOME, true)
        assertEquals(AlertPreferences(), viewModel.uiState.value.preferences)
    }

    @Test
    fun `GIVEN the hour sheet WHEN another hour is picked THEN it closes and the hour is stored once`() = runTest {
        val viewModel = viewModel()
        viewModel.executeIntent(NotificationSettingsIntent.SetHourSheetVisible(true))
        assertTrue(viewModel.uiState.value.hourSheetVisible)

        viewModel.executeIntent(NotificationSettingsIntent.SelectHour(18))
        viewModel.executeIntent(NotificationSettingsIntent.SelectHour(18))

        assertFalse(viewModel.uiState.value.hourSheetVisible)
        assertEquals(18, viewModel.uiState.value.preferences?.hour)
        assertEquals(listOf(18), preferences.hours)
    }

    @Test
    fun `GIVEN every type off WHEN the hour is tapped THEN the sheet stays closed`() = runTest {
        val viewModel = viewModel()
        AlertType.entries.forEach { viewModel.toggle(it, false) }

        viewModel.executeIntent(NotificationSettingsIntent.SetHourSheetVisible(true))

        assertFalse(viewModel.uiState.value.anyTypeEnabled)
        assertFalse(viewModel.uiState.value.hourSheetVisible)
    }

    @Test
    fun `GIVEN a failing storage WHEN saving THEN a message is shown and the value stays`() = runTest {
        val viewModel = viewModel()
        preferences.fail = true

        viewModel.toggle(AlertType.OVERDUE_PAYMENT, false)
        viewModel.executeIntent(NotificationSettingsIntent.SelectHour(7))

        assertEquals(
            listOf(SettingsMessage.NotificationsFailed, SettingsMessage.NotificationsFailed),
            messenger.shown.map { it.message },
        )
        assertEquals(AlertPreferences(), viewModel.uiState.value.preferences)
    }
}
