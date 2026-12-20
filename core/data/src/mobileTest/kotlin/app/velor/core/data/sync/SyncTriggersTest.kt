package app.velor.core.data.sync

import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.testing.finance.FakeSyncLocalStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class SyncTriggersTest {

    private class CountedStore(val count: MutableStateFlow<Int>) : SyncLocalStore by FakeSyncLocalStore() {
        override fun observePendingCount(): Flow<Int> = count
    }

    private class Setup(scope: CoroutineScope, auth: AuthState = verifiedUser()) {
        val auth = FakeAuth(auth)
        val storage = FakeStorage()
        val count = MutableStateFlow(0)
        val scheduler = RecordingScheduler()
        var runs = 0
        var outcome: SyncOutcome = SyncOutcome.Completed(0, 0, emptyList())
        val triggers = SyncTriggers(
            auth = this.auth,
            storage = storage,
            store = CountedStore(count),
            background = SyncBackgroundSchedule(scheduler),
            sync = { runs++; outcome },
            scope = scope,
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
            setup.count.value = 5
            setup.count.value = 6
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
    fun `growing pending changes synchronize once after ten seconds of quiet`() = runTest {
        val setup = setup()

        setup.count.value = 1
        advanceTimeBy(6.seconds)
        setup.count.value = 2
        advanceTimeBy(9.seconds)
        runCurrent()
        assertEquals(1, setup.runs)

        advanceTimeBy(2.seconds)
        runCurrent()
        assertEquals(2, setup.runs)
    }

    @Test
    fun `equal or falling pending counts never synchronize so stuck rows cannot loop`() = runTest {
        val setup = setup()
        setup.count.value = 4
        advanceTimeBy(11.seconds)
        runCurrent()
        val afterRise = setup.runs

        setup.count.value = 4
        setup.count.value = 3
        setup.count.value = 3
        advanceTimeBy(60.seconds)
        runCurrent()

        assertEquals(afterRise, setup.runs)
    }

    @Test
    fun `a rate limited answer does not start another run by itself`() = runTest {
        val setup = Setup(backgroundScope)
        setup.outcome = SyncOutcome.RateLimited(60.seconds)
        setup.triggers.onCreate()
        runCurrent()
        advanceTimeBy(120.seconds)
        runCurrent()

        assertEquals(1, setup.runs)
    }
}
