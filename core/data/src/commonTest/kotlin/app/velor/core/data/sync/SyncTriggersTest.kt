package app.velor.core.data.sync

import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeSyncLocalStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SyncTriggersTest {

    private class StampedStore(val stamp: MutableStateFlow<Long>) : SyncLocalStore by FakeSyncLocalStore() {
        override fun observePendingStamp(): Flow<Long> = stamp
    }

    private class Setup(
        scope: CoroutineScope,
        auth: AuthState = verifiedUser(),
        debounce: Duration = SyncTriggers.DEBOUNCE,
    ) {
        val auth = FakeAuth(auth)
        val storage = FakeStorage()
        val stamp = MutableStateFlow(0L)
        val reporter = RecordingReporter()
        val scheduler = RecordingScheduler()
        var runs = 0
        var failure: Exception? = null
        var outcome: SyncOutcome = SyncOutcome.Completed(emptyList())
        var hold: CompletableDeferred<Unit>? = null
        val running = MutableStateFlow(false)
        var pendingCurrency = false
        var currencyFailure: Exception? = null
        val clock = FakeFinanceClock()
        val triggers = SyncTriggers(
            auth = this.auth,
            storage = storage,
            store = StampedStore(stamp),
            background = SyncBackgroundSchedule(scheduler),
            sync = {
                runs++
                running.value = true
                try {
                    hold?.await()
                    failure?.let { throw it }
                    outcome
                } finally {
                    running.value = false
                }
            },
            isRunning = running,
            hasPendingCurrency = { currencyFailure?.let { throw it } ?: pendingCurrency },
            clock = clock,
            reporter = reporter,
            scope = scope,
            debounce = debounce,
        )
    }

    private fun TestScope.setup(auth: AuthState = verifiedUser()) =
        Setup(backgroundScope, auth).also {
            it.triggers.onCreate()
            runCurrent()
        }

    @Test
    fun `a ready session with a verified e-mail synchronizes once and schedules the background run`() = runTest {
        val setup = setup()

        assertEquals(1, setup.runs)
        assertEquals(1, setup.scheduler.requests.size)
        assertEquals(emptyList(), setup.scheduler.cancelled)
    }

    @Test
    fun `no session or an unverified e-mail never synchronizes and cancels the background run`() = runTest {
        listOf(AuthState.SignedOut, unverifiedUser()).forEach { state ->
            val setup = setup(state)
            setup.triggers.onAppResumed()
            setup.stamp.value = 5
            setup.stamp.value = 6
            advanceTimeBy(30.seconds)

            assertEquals(0, setup.runs)
            assertEquals(0, setup.scheduler.requests.size)
            assertEquals(listOf(SYNC_TASK_ID), setup.scheduler.cancelled)
        }
    }

    @Test
    fun `a session still loading waits and then synchronizes`() = runTest {
        val setup = setup(AuthState.Loading)
        assertEquals(0, setup.runs)
        assertEquals(emptyList(), setup.scheduler.cancelled)

        setup.auth.state.value = verifiedUser()
        runCurrent()

        assertEquals(1, setup.runs)
    }

    @Test
    fun `waits for the database to be ready and synchronizes again after it reopens`() = runTest {
        val setup = Setup(backgroundScope)
        setup.storage.move(FinanceStorageState.Opening)
        setup.triggers.onCreate()
        runCurrent()
        assertEquals(0, setup.runs)

        setup.storage.move(FinanceStorageState.Ready)
        runCurrent()
        assertEquals(1, setup.runs)

        setup.storage.move(FinanceStorageState.Opening)
        runCurrent()
        setup.storage.move(FinanceStorageState.Ready)
        runCurrent()
        assertEquals(2, setup.runs)
    }

    @Test
    fun `coming back to the app synchronizes only while ready`() = runTest {
        val setup = setup()

        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(2, setup.runs)

        setup.auth.state.value = AuthState.SignedOut
        runCurrent()
        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(2, setup.runs)
        assertEquals(listOf(SYNC_TASK_ID), setup.scheduler.cancelled)
    }

    @Test
    fun `the several signals of one return synchronize once`() = runTest {
        val setup = setup()
        val release = CompletableDeferred<Unit>()
        setup.hold = release

        repeat(3) {
            setup.triggers.onAppResumed()
            runCurrent()
        }
        release.complete(Unit)
        runCurrent()

        assertEquals(2, setup.runs)
    }

    @Test
    fun `a return during the first run is answered by it and a later one synchronizes again`() = runTest {
        val release = CompletableDeferred<Unit>()
        val setup = Setup(backgroundScope)
        setup.hold = release
        setup.triggers.onCreate()
        runCurrent()

        setup.triggers.onAppResumed()
        runCurrent()
        release.complete(Unit)
        runCurrent()
        assertEquals(1, setup.runs)

        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(2, setup.runs)
    }

    @Test
    fun `a return during a run that leaves changes to send synchronizes again after it`() = runTest {
        listOf(3L to false, 0L to true).forEach { (stamp, currency) ->
            val release = CompletableDeferred<Unit>()
            val setup = Setup(backgroundScope)
            setup.hold = release
            setup.stamp.value = stamp
            setup.pendingCurrency = currency
            setup.triggers.onCreate()
            runCurrent()

            setup.triggers.onAppResumed()
            runCurrent()
            setup.hold = null
            release.complete(Unit)
            runCurrent()

            assertEquals(2, setup.runs)
            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
        }
    }

    @Test
    fun `a return answered by a run that was suspended for long synchronizes again after it`() = runTest {
        listOf(SyncTriggers.MAX_ANSWERING_RUN to 1, 1.hours to 2, (-1).hours to 2).forEach { (elapsed, expectedRuns) ->
            val release = CompletableDeferred<Unit>()
            val setup = Setup(backgroundScope)
            setup.hold = release
            setup.triggers.onCreate()
            runCurrent()

            setup.clock.now += elapsed
            setup.triggers.onAppResumed()
            runCurrent()
            setup.hold = null
            release.complete(Unit)
            runCurrent()

            assertEquals(expectedRuns, setup.runs)
            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
        }
    }

    @Test
    fun `a failure reading what is pending is reported and keeps the triggers working`() = runTest {
        val release = CompletableDeferred<Unit>()
        val setup = Setup(backgroundScope)
        setup.hold = release
        setup.currencyFailure = IllegalStateException("unreadable")
        setup.triggers.onCreate()
        runCurrent()

        setup.triggers.onAppResumed()
        runCurrent()
        setup.hold = null
        release.complete(Unit)
        runCurrent()
        assertEquals(2, setup.runs)

        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(3, setup.runs)
    }

    @Test
    fun `a return during a run that does not complete synchronizes again at once`() = runTest {
        val release = CompletableDeferred<Unit>()
        val setup = Setup(backgroundScope)
        setup.hold = release
        setup.outcome = SyncOutcome.Offline
        setup.triggers.onCreate()
        runCurrent()

        setup.triggers.onAppResumed()
        runCurrent()
        setup.hold = null
        release.complete(Unit)
        runCurrent()

        assertEquals(2, setup.runs)
    }

    @Test
    fun `local writes synchronize once after ten seconds of quiet`() = runTest {
        val setup = setup()

        setup.stamp.value = 1
        advanceTimeBy(6.seconds)
        setup.stamp.value = 2
        advanceTimeBy(9.seconds)
        runCurrent()
        assertEquals(1, setup.runs)

        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(2, setup.runs)
    }

    @Test
    fun `a write already sent when the debounce ends does not synchronize`() = runTest {
        val setup = setup()

        setup.stamp.value = 13
        advanceTimeBy(1.seconds)
        setup.stamp.value = 0
        pass(1.minutes)

        assertEquals(1, setup.runs)
    }

    @Test
    fun `a write during a run is checked only after the run ends`() = runTest {
        listOf(0L to 1, 2L to 2).forEach { (stampLeft, expectedRuns) ->
            val release = CompletableDeferred<Unit>()
            val setup = Setup(backgroundScope)
            setup.hold = release
            setup.triggers.onCreate()
            runCurrent()

            setup.stamp.value = 2
            pass(SyncTriggers.DEBOUNCE)
            setup.hold = null
            setup.stamp.value = stampLeft
            release.complete(Unit)
            runCurrent()

            assertEquals(expectedRuns, setup.runs)
            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
        }
    }

    @Test
    fun `a write during a run started elsewhere synchronizes after that run ends`() = runTest {
        val setup = setup()
        setup.running.value = true

        setup.stamp.value = 1
        pass(SyncTriggers.DEBOUNCE)
        assertEquals(1, setup.runs)

        setup.running.value = false
        runCurrent()
        assertEquals(2, setup.runs)
    }

    @Test
    fun `a write already sent still synchronizes when the main currency is pending`() = runTest {
        val setup = setup()
        setup.pendingCurrency = true

        setup.stamp.value = 13
        advanceTimeBy(1.seconds)
        setup.stamp.value = 0
        pass(SyncTriggers.DEBOUNCE)

        assertEquals(2, setup.runs)
    }

    @Test
    fun `an equal or falling stamp never synchronizes so stuck rows cannot loop`() = runTest {
        val setup = setup()
        setup.stamp.value = 4
        advanceTimeBy(11.seconds)
        runCurrent()
        val afterRise = setup.runs

        setup.stamp.value = 4
        setup.stamp.value = 3
        setup.stamp.value = 3
        advanceTimeBy(60.seconds)
        runCurrent()

        assertEquals(afterRise, setup.runs)
    }

    @Test
    fun `a rate limited answer runs again after the wait the server asked for`() = runTest {
        val setup = failing(SyncOutcome.RateLimited(60.seconds))

        pass(59.seconds)
        assertEquals(1, setup.runs)
        pass(1.seconds)
        assertEquals(2, setup.runs)

        setup.outcome = SyncOutcome.Completed(emptyList())
        pass(60.seconds)
        pass(10.minutes)

        assertEquals(3, setup.runs)
    }

    @Test
    fun `a rate limited wait does not use up the retries of a later failure`() = runTest {
        val setup = failing(SyncOutcome.RateLimited(60.seconds))
        setup.outcome = SyncOutcome.ServerError
        pass(60.seconds)
        assertEquals(2, setup.runs)

        listOf(5, 15, 45).forEach { pass(it.seconds) }
        pass(10.minutes)

        assertEquals(5, setup.runs)
    }

    @Test
    fun `a rate limit with no wait left does not run in a tight loop`() = runTest {
        val setup = failing(SyncOutcome.RateLimited(Duration.ZERO))

        pass(4.seconds)
        assertEquals(1, setup.runs)
        pass(1.seconds)

        assertEquals(2, setup.runs)
    }

    @Test
    fun `the debounce can be shorter than the default`() = runTest {
        val setup = Setup(backgroundScope, debounce = 2.seconds)
        setup.triggers.onCreate()
        runCurrent()

        setup.stamp.value = 1
        pass(1.seconds)
        assertEquals(1, setup.runs)
        pass(1.seconds)

        assertEquals(2, setup.runs)
    }

    @Test
    fun `editing a row that was already pending raises the stamp and synchronizes`() = runTest {
        val setup = setup()
        setup.stamp.value = 3
        advanceTimeBy(11.seconds)
        runCurrent()
        val afterFirst = setup.runs

        setup.stamp.value = 4
        advanceTimeBy(11.seconds)
        runCurrent()

        assertEquals(afterFirst + 1, setup.runs)
    }

    @Test
    fun `an unexpected failure of a run is reported by type and later triggers still run`() = runTest {
        val setup = Setup(backgroundScope)
        setup.failure = IllegalStateException("secret@email.com")
        setup.triggers.onCreate()
        runCurrent()

        assertEquals(listOf("IllegalStateException"), setup.reporter.errors.map { it::class.simpleName })
        setup.failure = null
        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(2, setup.runs)
    }

    private fun TestScope.failing(outcome: SyncOutcome) = Setup(backgroundScope).also {
        it.outcome = outcome
        it.triggers.onCreate()
        runCurrent()
    }

    private fun TestScope.pass(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    @Test
    fun `a failure that may pass is retried after each wait and then stops`() = runTest {
        listOf(
            SyncOutcome.ServerError,
            SyncOutcome.Offline,
            SyncOutcome.OwnerChanged,
            SyncOutcome.Interrupted,
        ).forEach { outcome ->
            val setup = failing(outcome)
            listOf(5, 15, 45).forEachIndexed { index, wait ->
                pass(wait.seconds - 1.seconds)
                assertEquals(index + 1, setup.runs)
                pass(1.seconds)
                assertEquals(index + 2, setup.runs)
            }

            pass(10.minutes)

            assertEquals(4, setup.runs)
            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
        }
    }

    @Test
    fun `other outcomes are not retried`() = runTest {
        listOf(
            SyncOutcome.SessionInvalid,
            SyncOutcome.EmailNotVerified,
            SyncOutcome.UpdateRequired,
            SyncOutcome.StorageUnavailable,
            SyncOutcome.Completed(emptyList()),
        ).forEach { outcome ->
            val setup = failing(outcome)

            pass(10.minutes)

            assertEquals(1, setup.runs)
            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
        }
    }

    @Test
    fun `a trigger during a wait synchronizes at once and starts the sequence over`() = runTest {
        val setup = failing(SyncOutcome.ServerError)
        pass(5.seconds)
        pass(10.seconds)

        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(3, setup.runs)

        pass(5.seconds)
        assertEquals(4, setup.runs)
    }

    @Test
    fun `signing out during a wait cancels the retries`() = runTest {
        val setup = failing(SyncOutcome.ServerError)

        setup.auth.state.value = AuthState.SignedOut
        runCurrent()
        pass(10.minutes)

        assertEquals(1, setup.runs)
    }

    @Test
    fun `GIVEN a ready app WHEN it comes back THEN only the run that serves the return is a resume run`() = runTest {
        val setup = setup()
        assertFalse(setup.triggers.isResumeRun.value)
        val release = CompletableDeferred<Unit>()
        setup.hold = release

        setup.triggers.onAppResumed()
        runCurrent()
        assertTrue(setup.triggers.isResumeRun.value)

        release.complete(Unit)
        runCurrent()
        assertFalse(setup.triggers.isResumeRun.value)
        assertEquals(2, setup.runs)
    }

    @Test
    fun `GIVEN a run in progress WHEN the app comes back THEN that run and its follow up are resume runs`() =
        runTest {
            val release = CompletableDeferred<Unit>()
            val setup = Setup(backgroundScope)
            setup.hold = release
            setup.pendingCurrency = true
            setup.triggers.onCreate()
            runCurrent()
            assertFalse(setup.triggers.isResumeRun.value)

            setup.triggers.onAppResumed()
            runCurrent()
            assertTrue(setup.triggers.isResumeRun.value)

            val followUp = CompletableDeferred<Unit>()
            setup.hold = followUp
            release.complete(Unit)
            runCurrent()
            assertEquals(2, setup.runs)
            assertTrue(setup.triggers.isResumeRun.value)

            followUp.complete(Unit)
            runCurrent()
            assertFalse(setup.triggers.isResumeRun.value)
        }

    @Test
    fun `GIVEN a ready app WHEN a local write synchronizes THEN it is not a resume run`() = runTest {
        val setup = setup()
        setup.hold = CompletableDeferred()

        setup.stamp.value = 1
        advanceTimeBy(SyncTriggers.DEBOUNCE + 1.seconds)

        assertEquals(2, setup.runs)
        assertFalse(setup.triggers.isResumeRun.value)
    }

    @Test
    fun `GIVEN a return that failed WHEN it is retried THEN the retry is not a resume run`() = runTest {
        val setup = setup()
        setup.outcome = SyncOutcome.Offline
        setup.triggers.onAppResumed()
        runCurrent()
        assertEquals(2, setup.runs)
        setup.hold = CompletableDeferred()

        advanceTimeBy(1.hours)

        assertEquals(3, setup.runs)
        assertFalse(setup.triggers.isResumeRun.value)
    }

    @Test
    fun `GIVEN a resume run WHEN the user leaves and another signs in THEN nothing stays marked as resume`() =
        runTest {
            val setup = setup()
            setup.hold = CompletableDeferred()
            setup.triggers.onAppResumed()
            runCurrent()
            assertTrue(setup.triggers.isResumeRun.value)

            setup.auth.state.value = AuthState.SignedOut
            runCurrent()
            assertFalse(setup.triggers.isResumeRun.value)

            setup.auth.state.value = verifiedUser("user-2")
            runCurrent()
            assertEquals(3, setup.runs)
            assertFalse(setup.triggers.isResumeRun.value)
        }
}
