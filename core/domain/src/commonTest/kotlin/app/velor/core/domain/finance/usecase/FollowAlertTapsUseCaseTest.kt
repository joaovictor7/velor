@file:OptIn(ExperimentalCoroutinesApi::class)

package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeAlertRepository
import app.velor.core.domain.finance.FakeAlertStorage
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.AlertTap
import app.velor.core.domain.finance.model.AlertTarget
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertTapCenter
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class FollowAlertTapsUseCaseTest {

    private val taps = AlertTapCenter()
    private val auth = FakeStorageAuthRepository("u1")
    private val storage = FakeAlertStorage()
    private val alerts = FakeAlertRepository()
    private val tap = AlertTap("u1", AlertType.OVERDUE_PAYMENT, TODAY, listOf("e"))
    private val targets = mutableListOf<AlertTarget>()

    private var failReading = false

    private fun TestScope.follow(canShow: Boolean = true) {
        val stored = FakeLedgerReadingRepository(
            FakeFinancialAccountRepository(listOf(account())),
            FakeFinancialTransactionRepository(listOf(transaction("e"))),
        )
        val observeLedger = ObserveLedgerUseCase(
            readings = object : LedgerReadingRepository {
                override fun observe() = if (failReading) flow { error("disk") } else stored.observe()
            },
            clock = FakeFinanceClock(today = TODAY),
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        val useCase = FollowAlertTapsUseCase(taps, auth, storage, observeLedger, MarkAlertGroupReadUseCase(alerts))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            useCase { canShow }.toList(targets)
        }
    }

    @Test
    fun `GIVEN the signed in owner WHEN tapping THEN marks that group and emits the target`() = runTest {
        follow()

        taps.open(tap)
        runCurrent()

        assertEquals(listOf<AlertTarget>(AlertTarget.Entry("e")), targets)
        assertEquals(listOf(AlertType.OVERDUE_PAYMENT to TODAY), alerts.markedGroups)
        assertNull(taps.pending.value)
    }

    @Test
    fun `GIVEN session and database not ready WHEN tapping THEN waits for both`() = runTest {
        auth.load()
        storage.state.value = FinanceStorageState.Opening
        follow()

        taps.open(tap)
        runCurrent()
        assertTrue(targets.isEmpty())
        assertEquals(tap, taps.pending.value)

        auth.use("u1")
        runCurrent()
        assertTrue(targets.isEmpty())

        storage.state.value = FinanceStorageState.Ready
        runCurrent()
        assertEquals(1, targets.size)
    }

    @Test
    fun `GIVEN a tap of another user WHEN signed in THEN discards it`() = runTest {
        follow()

        taps.open(tap.copy(userId = "u2"))
        runCurrent()

        assertTrue(targets.isEmpty())
        assertTrue(alerts.markedGroups.isEmpty())
        assertNull(taps.pending.value)
    }

    @Test
    fun `GIVEN the screen cannot be shown WHEN tapping THEN keeps unread emits nothing and consumes`() = runTest {
        follow(canShow = false)

        taps.open(tap)
        runCurrent()

        assertTrue(targets.isEmpty())
        assertTrue(alerts.markedGroups.isEmpty())
        assertNull(taps.pending.value)
    }

    @Test
    fun `GIVEN marking as read fails WHEN tapping THEN still navigates`() = runTest {
        alerts.markFailure = IllegalStateException()
        follow()

        taps.open(tap)
        runCurrent()

        assertEquals(1, targets.size)
    }

    @Test
    fun `GIVEN a reading that fails WHEN tapping again after it recovers THEN the second tap navigates`() = runTest {
        failReading = true
        follow()
        taps.open(tap)
        runCurrent()
        assertTrue(targets.isEmpty())
        assertTrue(alerts.markedGroups.isEmpty())
        assertNull(taps.pending.value)

        failReading = false
        taps.open(tap)
        runCurrent()

        assertEquals(listOf<AlertTarget>(AlertTarget.Entry("e")), targets)
        assertNull(taps.pending.value)
    }
}
