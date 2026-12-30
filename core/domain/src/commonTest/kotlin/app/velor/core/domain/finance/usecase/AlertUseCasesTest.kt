@file:OptIn(ExperimentalCoroutinesApi::class)

package app.velor.core.domain.finance.usecase

import app.cash.turbine.test
import app.velor.core.domain.finance.FakeAlertPreferences
import app.velor.core.domain.finance.FakeAlertRepository
import app.velor.core.domain.finance.FakeAlertScheduler
import app.velor.core.domain.finance.FakeHideValues
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

class AlertUseCasesTest {

    private val clock = FakeFinanceClock(today = TODAY)
    private val start = TODAY.atStartOfDayIn(clock.timeZone())
    private val alerts = FakeAlertRepository()
    private val preferences = FakeAlertPreferences()
    private val appPreferences = FakeHideValues()
    private val scheduler = FakeAlertScheduler()

    init {
        clock.now = start + 12.hours
    }

    private fun TestScope.observeLedger(vararg transactions: FinancialTransaction) = ObserveLedgerUseCase(
        readings = FakeLedgerReadingRepository(
            FakeFinancialAccountRepository(listOf(account())),
            FakeFinancialTransactionRepository(transactions.toList()),
        ),
        clock = clock,
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun TestScope.observeAlerts(vararg transactions: FinancialTransaction) = ObserveAlertsUseCase(
        observeLedger(*transactions),
        alerts,
        preferences,
        appPreferences,
        FakeCategoryRepository(),
        clock,
        StandardTestDispatcher(testScheduler),
    )

    private fun TestScope.replan(vararg transactions: FinancialTransaction) = ReplanAlertsUseCase(
        observeLedger(*transactions),
        alerts,
        preferences,
        appPreferences,
        FakeCategoryRepository(),
        scheduler,
        clock,
        StandardTestDispatcher(testScheduler),
    )

    private fun alert(
        targetId: String,
        day: LocalDate,
        notifyAt: Instant,
        type: AlertType = AlertType.OVERDUE_PAYMENT,
        read: Boolean = false,
    ) = Alert("${type.name}:$targetId:$day", type, targetId, day, notifyAt, read)

    private fun overdue(id: String) = transaction(id, date = LocalDate(2026, 6, 14))

    @Test
    fun `GIVEN pending entries WHEN replanning THEN stores and schedules only the future groups`() = runTest {
        replan(
            transaction("past", date = LocalDate(2026, 6, 14)),
            transaction("future", date = LocalDate(2026, 6, 20)),
        )()

        val groups = scheduler.scheduled.single()
        assertEquals(listOf(LocalDate(2026, 6, 21)), groups.map { it.day })
        assertEquals(-1_000L, groups.single().totalCents)
        assertEquals(clock.now - 90.days, alerts.discardedBefore)
    }

    @Test
    fun `GIVEN hidden values WHEN replanning THEN the scheduled group carries no amount`() = runTest {
        appPreferences.hideValues.value = true

        replan(transaction("e", date = LocalDate(2026, 6, 20)))()

        val group = scheduler.scheduled.single().single()
        assertNull(group.totalCents)
        assertNull(group.items.single().amountCents)
    }

    @Test
    fun `GIVEN no support WHEN replanning THEN touches nothing`() = runTest {
        scheduler.isSupported = false

        replan(transaction("e"))()

        assertEquals(0, alerts.replacements)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun `GIVEN delivered and future alerts WHEN observing THEN shows the delivered ones newest day first`() = runTest {
        alerts.rows.value = listOf(
            alert("old", LocalDate(2026, 6, 15), start + 1.hours, read = true),
            alert("new", LocalDate(2026, 6, 15), start + 9.hours),
            alert("later", LocalDate(2026, 6, 15), start + 13.hours),
        )

        observeAlerts(overdue("old"), overdue("new"), overdue("later")).invoke().test {
            val day = awaitItem().single()
            assertEquals(listOf("new", "old"), day.entries.map { it.item.targetId })
            assertEquals(listOf(false, true), day.entries.map { it.read })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `GIVEN two days WHEN observing THEN groups by day with the newest first`() = runTest {
        alerts.rows.value = listOf(
            alert("paid", LocalDate(2026, 6, 10), start - 5.days),
            alert("e", LocalDate(2026, 6, 15), start + 9.hours),
        )

        observeAlerts(transaction("paid", settled = true), overdue("e")).invoke().test {
            assertEquals(listOf(LocalDate(2026, 6, 15), LocalDate(2026, 6, 10)), awaitItem().map { it.day })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `GIVEN an alert still to come WHEN its instant passes THEN it shows within a minute`() = runTest {
        alerts.rows.value = listOf(alert("e", LocalDate(2026, 6, 15), start + 13.hours))

        observeAlerts(overdue("e")).invoke().test {
            assertTrue(awaitItem().isEmpty())
            clock.now = start + 13.hours
            advanceTimeBy(1.minutes + 1.seconds)
            assertEquals("e", awaitItem().single().entries.single().item.targetId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `GIVEN a type turned off WHEN observing THEN it hides until turned on again`() = runTest {
        alerts.rows.value = listOf(alert("e", LocalDate(2026, 6, 15), start + 9.hours))

        observeAlerts(overdue("e")).invoke().test {
            assertEquals(1, awaitItem().size)
            preferences.setEnabled(AlertType.OVERDUE_PAYMENT, false)
            assertTrue(awaitItem().isEmpty())
            preferences.setEnabled(AlertType.OVERDUE_PAYMENT, true)
            assertEquals(1, awaitItem().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `GIVEN unread alerts WHEN counting and marking all THEN the count drops to zero`() = runTest {
        alerts.rows.value = listOf(
            alert("x", LocalDate(2026, 6, 15), start + 9.hours),
            alert("y", LocalDate(2026, 6, 15), start + 9.hours),
            alert("read", LocalDate(2026, 6, 15), start + 9.hours, read = true),
            alert("later", LocalDate(2026, 6, 15), start + 13.hours),
        )
        val observe = observeAlerts(overdue("x"), overdue("y"), overdue("read"), overdue("later"))

        ObserveUnreadAlertCountUseCase(observe).invoke().test {
            assertEquals(2, awaitItem())
            MarkAllAlertsReadUseCase(alerts, clock)()
            assertEquals(0, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(clock.now, alerts.readUntil)
        assertEquals(false, alerts.rows.value.single { it.targetId == "later" }.read)
    }

    @Test
    fun `GIVEN a group WHEN marking it read THEN asks only for that type and day`() = runTest {
        MarkAlertGroupReadUseCase(alerts)(AlertType.EXPECTED_INCOME, TODAY)

        assertEquals(listOf(AlertType.EXPECTED_INCOME to TODAY), alerts.markedGroups)
    }

    @Test
    fun `GIVEN the ledger already being followed WHEN replanning right after a write THEN the paid entry is left out`() =
        runTest {
            val entry = transaction("e", date = LocalDate(2026, 6, 20))
            val transactions = FakeFinancialTransactionRepository(listOf(entry))
            val stored = FakeLedgerReadingRepository(FakeFinancialAccountRepository(listOf(account())), transactions)
            val slow = object : LedgerReadingRepository {
                var reads = 0

                override fun observe() = stored.observe().onEach { if (reads++ > 0) delay(100.milliseconds) }
            }
            val observeLedger = ObserveLedgerUseCase(
                readings = slow,
                clock = clock,
                dispatcher = StandardTestDispatcher(testScheduler),
            )
            backgroundScope.launch { observeLedger().collect {} }
            runCurrent()
            val replan = ReplanAlertsUseCase(
                observeLedger,
                alerts,
                preferences,
                appPreferences,
                FakeCategoryRepository(),
                scheduler,
                clock,
                StandardTestDispatcher(testScheduler),
            )

            transactions.upsert(entry.copy(settled = true))
            replan()

            assertEquals(emptyList(), scheduler.scheduled.single())
        }

    private fun dueOn(id: String, day: Int) = alert(id, LocalDate(2026, 6, day), start - ((15 - day) * 24).hours + 9.hours)

    private fun lastNight() = alert("late", LocalDate(2026, 6, 14), start - 1.hours)

    @Test
    fun `GIVEN an alert of today still pending WHEN replanning hours later THEN it is due`() = runTest {
        alerts.rows.value = listOf(dueOn("today", 15), dueOn("paid", 15))

        replan(overdue("today"), overdue("paid").copy(settled = true))()

        val group = scheduler.due.single().single()
        assertEquals(listOf("today"), group.items.map { it.targetId })
        assertEquals(-1_000L, group.totalCents)
    }

    @Test
    fun `GIVEN an alert of last night WHEN replanning within two hours THEN it is due`() = runTest {
        clock.now = start + 1.hours
        alerts.rows.value = listOf(lastNight())

        replan(transaction("late", date = LocalDate(2026, 6, 13)))()

        assertEquals(listOf(LocalDate(2026, 6, 14)), scheduler.due.single().map { it.day })
    }

    @Test
    fun `GIVEN an alert of last night WHEN replanning after two hours THEN it is not due`() = runTest {
        clock.now = start + 1.hours + 1.minutes
        alerts.rows.value = listOf(lastNight())

        replan(transaction("late", date = LocalDate(2026, 6, 13)))()

        assertEquals(emptyList(), scheduler.due.single())
    }

    @Test
    fun `GIVEN an alert of yesterday morning WHEN replanning THEN it is not due`() = runTest {
        alerts.rows.value = listOf(dueOn("yesterday", 14))

        replan(transaction("yesterday", date = LocalDate(2026, 6, 13)))()

        assertEquals(emptyList(), scheduler.due.single())
    }

    @Test
    fun `GIVEN a type turned off WHEN replanning THEN nothing of it is due`() = runTest {
        alerts.rows.value = listOf(dueOn("today", 15))
        preferences.setEnabled(AlertType.OVERDUE_PAYMENT, false)

        replan(overdue("today"))()

        assertEquals(emptyList(), scheduler.due.single())
    }

    @Test
    fun `GIVEN hidden values WHEN replanning THEN the due group carries no amount`() = runTest {
        alerts.rows.value = listOf(dueOn("today", 15))
        appPreferences.hideValues.value = true

        replan(overdue("today"))()

        val group = scheduler.due.single().single()
        assertNull(group.totalCents)
        assertNull(group.items.single().amountCents)
    }

    @Test
    fun `GIVEN the ledger being followed WHEN asking for the current one THEN it has the latest write`() = runTest {
        val transactions = FakeFinancialTransactionRepository(listOf(transaction("e")))
        val observeLedger = ObserveLedgerUseCase(
            readings = FakeLedgerReadingRepository(FakeFinancialAccountRepository(listOf(account())), transactions),
            clock = clock,
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        backgroundScope.launch { observeLedger().collect {} }
        runCurrent()

        transactions.upsert(transaction("e").copy(settled = true))

        assertEquals(true, observeLedger.current().transactions.single().settled)
    }

    @Test
    fun `GIVEN a reading that fails WHEN asking for the current ledger THEN the failure is thrown`() = runTest {
        val observeLedger = ObserveLedgerUseCase(
            readings = object : LedgerReadingRepository {
                override fun observe(): Flow<LedgerReading> = flow { throw IllegalStateException("disk") }
            },
            clock = clock,
            dispatcher = StandardTestDispatcher(testScheduler),
        )

        assertFailsWith<IllegalStateException> { observeLedger.current() }
    }
}

