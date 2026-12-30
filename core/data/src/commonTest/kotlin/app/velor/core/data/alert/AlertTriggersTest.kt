@file:OptIn(ExperimentalCoroutinesApi::class)

package app.velor.core.data.alert

import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.domain.finance.repository.AlertRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ReplanAlertsUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class AlertTriggersTest {

    private class Scheduler : AlertScheduler {
        override val isSupported = true
        var replans = 0
        var cancellations = 0
        var failure: Throwable? = null

        override suspend fun schedule(upcoming: List<AlertGroup>, due: List<AlertGroup>) {
            replans++
            failure?.let { throw it }
        }

        override suspend fun cancelAll() {
            cancellations++
        }
    }

    private class Alerts : AlertRepository {
        override fun observeAll() = MutableStateFlow(emptyList<Alert>())

        override suspend fun replaceUpcoming(planned: List<Alert>, now: Instant, discardBefore: Instant) = planned

        override suspend fun markAllRead(until: Instant) = Unit

        override suspend fun markGroupRead(type: AlertType, day: LocalDate) = Unit
    }

    private class Preferences : AlertPreferencesRepository {
        override val preferences = MutableStateFlow(AlertPreferences())
        override val explanationShown = MutableStateFlow(false)

        override suspend fun markExplanationShown() = Unit

        override suspend fun setEnabled(type: AlertType, enabled: Boolean) = Unit

        override suspend fun setHour(hour: Int) {
            preferences.update { it.copy(hour = hour) }
        }
    }

    private class HideValues : AppPreferencesRepository {
        override val theme = MutableStateFlow(Theme.AUTO)
        override val hideValues = MutableStateFlow(false)

        override suspend fun setTheme(theme: Theme) = Unit

        override suspend fun setHideValues(hidden: Boolean) {
            hideValues.value = hidden
        }
    }

    private class Storage : FinanceStorage {
        override val state = MutableStateFlow<FinanceStorageState>(FinanceStorageState.Ready)
        override val generation = MutableStateFlow(0L)
        override val keepsDataOnDevice = true

        override suspend fun retry() = Unit

        override suspend fun recoverUnreadable() = false
    }

    private val auth = FakeStorageAuthRepository("u1")
    private val storage = Storage()
    private val scheduler = Scheduler()
    private val preferences = Preferences()
    private val appPreferences = HideValues()
    private val categories = FakeCategoryRepository()
    private val clock = FakeFinanceClock()

    private fun TestScope.start() {
        val observeLedger = ObserveLedgerUseCase(
            readings = FakeLedgerReadingRepository(
                FakeFinancialAccountRepository(),
                FakeFinancialTransactionRepository(),
            ),
            clock = clock,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val replan = ReplanAlertsUseCase(
            observeLedger, Alerts(), preferences, appPreferences, categories, scheduler, clock,
            StandardTestDispatcher(testScheduler),
        )
        AlertTriggers(
            auth, storage, observeLedger, categories, preferences, appPreferences, scheduler, replan, backgroundScope,
        ).onCreate()
        settle()
    }

    private fun TestScope.settle() {
        runCurrent()
        advanceTimeBy(2.seconds)
        runCurrent()
    }

    @Test
    fun `GIVEN an open session WHEN starting THEN replans once after it settles`() = runTest {
        start()

        assertEquals(1, scheduler.replans)
        assertEquals(0, scheduler.cancellations)
    }

    @Test
    fun `GIVEN preferences privacy and day changes WHEN they settle THEN replans each time`() = runTest {
        start()

        preferences.setHour(18)
        settle()
        appPreferences.setHideValues(true)
        settle()
        clock.today = LocalDate(2026, 6, 16)
        settle()

        assertEquals(4, scheduler.replans)
    }

    @Test
    fun `GIVEN several changes in a row WHEN they settle THEN replans once`() = runTest {
        start()

        preferences.setHour(10)
        runCurrent()
        preferences.setHour(11)
        settle()

        assertEquals(2, scheduler.replans)
    }

    @Test
    fun `GIVEN a session WHEN signing out THEN cancels everything and stops replanning`() = runTest {
        start()

        auth.signOut()
        settle()
        preferences.setHour(18)
        settle()

        assertEquals(1, scheduler.cancellations)
        assertEquals(1, scheduler.replans)
    }

    @Test
    fun `GIVEN a session still loading or a closed database WHEN starting THEN neither cancels nor replans`() = runTest {
        auth.load()
        start()
        assertEquals(0, scheduler.cancellations)
        assertEquals(0, scheduler.replans)

        auth.use("u1")
        storage.state.value = FinanceStorageState.Opening
        settle()

        assertEquals(0, scheduler.cancellations)
        assertEquals(0, scheduler.replans)
    }

    @Test
    fun `GIVEN a failing replan WHEN something changes again THEN keeps following`() = runTest {
        scheduler.failure = IllegalStateException()
        start()

        scheduler.failure = null
        preferences.setHour(18)
        settle()

        assertEquals(2, scheduler.replans)
    }
}
