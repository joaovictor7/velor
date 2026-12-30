package app.velor.feature.home.presentation.ui.notifications.viewmodel

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.usecase.MarkAllAlertsReadUseCase
import app.velor.core.domain.finance.usecase.ObserveAlertsUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.home.analytic.screen.NotificationsScreenAnalytic
import app.velor.feature.home.presentation.FakeAlertPreferencesRepository
import app.velor.feature.home.presentation.FakeAlerts
import app.velor.feature.home.presentation.TEST_NOW
import app.velor.feature.home.presentation.TEST_TODAY
import app.velor.feature.home.presentation.testAccount
import app.velor.feature.home.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest : BaseTest() {

    private val preferences = object : AppPreferencesRepository {
        override val theme: Flow<Theme> = MutableStateFlow(Theme.AUTO)
        override val hideValues: Flow<Boolean> = MutableStateFlow(false)

        override suspend fun setTheme(theme: Theme) = Unit

        override suspend fun setHideValues(hidden: Boolean) = Unit
    }

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a")))
    private val transactions =
        FakeFinancialTransactionRepository(listOf(testTransaction("e", date = LocalDate(2026, 6, 14), settled = false)))
    private val alerts = FakeAlerts(
        listOf(
            Alert("x", AlertType.OVERDUE_PAYMENT, "e", TEST_TODAY, TEST_NOW - 1.hours),
            Alert("later", AlertType.OVERDUE_PAYMENT, "e", TEST_TODAY, TEST_NOW + 1.hours),
        ),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private val created = mutableListOf<NotificationsViewModel>()

    private fun areaTest(block: suspend TestScope.() -> Unit) = runTest {
        try {
            block()
        } finally {
            created.forEach { it.viewModelScope.cancel() }
        }
    }

    private fun TestScope.viewModel(visible: Boolean = true) = NotificationsViewModel(
        analyticSender = analyticSender,
        observeAlerts = ObserveAlertsUseCase(
            observeLedger = ObserveLedgerUseCase(
                FakeLedgerReadingRepository(accounts, transactions),
                clock,
                UnconfinedTestDispatcher(testScheduler),
            ),
            alerts = alerts,
            preferences = FakeAlertPreferencesRepository(),
            appPreferences = preferences,
            categories = FakeCategoryRepository(),
            clock = clock,
            dispatcher = UnconfinedTestDispatcher(testScheduler),
        ),
        markAllRead = MarkAllAlertsReadUseCase(alerts, clock),
        clock = clock,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, NotificationsScreenAnalytic),
    ).also {
        created += it
        if (visible) it.executeIntent(NotificationsIntent.VisibilityChanged(true))
    }

    private fun NotificationsViewModel.shownIds() = uiState.value.days.flatMap { it.entries }.map { it.item.alertId }

    @Test
    fun `GIVEN an unread alert WHEN opening THEN it is marked read and its dot stays`() = areaTest {
        val viewModel = viewModel()
        runCurrent()

        assertEquals(NotificationsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(TEST_TODAY, viewModel.uiState.value.today)
        assertEquals(listOf("x"), viewModel.shownIds())
        assertEquals(listOf(TEST_NOW), alerts.readUntil)
        assertEquals(true, viewModel.uiState.value.days.single().entries.single().read)
        assertEquals(setOf("x"), viewModel.uiState.value.unreadIds)
    }

    @Test
    fun `GIVEN the area not visible WHEN it resumes THEN only then it marks and keeps the dots`() = areaTest {
        val viewModel = viewModel(visible = false)
        runCurrent()

        assertEquals(NotificationsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(emptyList(), alerts.readUntil)
        assertEquals(setOf("x"), viewModel.uiState.value.unreadIds)

        viewModel.executeIntent(NotificationsIntent.VisibilityChanged(true))
        runCurrent()

        assertEquals(listOf(TEST_NOW), alerts.readUntil)
        assertEquals(true, viewModel.uiState.value.days.single().entries.single().read)
        assertEquals(setOf("x"), viewModel.uiState.value.unreadIds)
    }

    @Test
    fun `GIVEN the area left WHEN a new alert arrives THEN it stays unread`() = areaTest {
        val viewModel = viewModel()
        runCurrent()
        viewModel.executeIntent(NotificationsIntent.VisibilityChanged(false))

        alerts.rows.value += Alert("new", AlertType.OVERDUE_PAYMENT, "e", TEST_TODAY, TEST_NOW - 1.hours)
        runCurrent()

        assertEquals(listOf(TEST_NOW), alerts.readUntil)
        assertEquals(setOf("x", "new"), viewModel.uiState.value.unreadIds)
    }

    @Test
    fun `GIVEN marking that fails WHEN opening THEN the list is still shown`() = areaTest {
        alerts.failMarking = true
        val viewModel = viewModel()
        runCurrent()

        assertEquals(NotificationsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(setOf("x"), viewModel.uiState.value.unreadIds)
    }

    @Test
    fun `GIVEN a failed reading WHEN retrying THEN the list shows`() = areaTest {
        alerts.failReading = true
        val viewModel = viewModel()
        runCurrent()
        assertEquals(NotificationsStatus.Error, viewModel.uiState.value.status)

        alerts.failReading = false
        viewModel.executeIntent(NotificationsIntent.Retry)
        runCurrent()

        assertEquals(NotificationsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(listOf("x"), viewModel.shownIds())
    }

    @Test
    fun `GIVEN a line WHEN tapped THEN a statement opens the account and the others the entry`() = areaTest {
        val viewModel = viewModel()
        fun item(type: AlertType) =
            AlertItem("x", type, "id", "Name", -1, "BRL", TEST_TODAY, null, settled = false)

        viewModel.uiEvent.test {
            AlertType.entries.forEach { type ->
                viewModel.executeIntent(NotificationsIntent.OpenItem(item(type)))
                val key = if (type == AlertType.STATEMENT_CLOSING) {
                    AccountDetailNavKey("id")
                } else {
                    TransactionDetailNavKey("id")
                }

                assertEquals(NotificationsUiEvent.NavigateTo(NavigationModel(key)), awaitItem())
            }
        }
    }
}
