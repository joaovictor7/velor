package app.velor.core.data.sync

import app.velor.core.data.background.WorkResult
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.testing.finance.FakeSyncServer
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class SyncBackgroundWorkerTest {

    private class Setup(
        auth: AuthState = verifiedUser(),
        storage: FinanceStorageState = FinanceStorageState.Ready,
        var outcome: suspend () -> SyncOutcome = { SyncOutcome.Completed(0, 0, emptyList()) },
    ) {
        val auth = FakeAuth(auth)
        val storage = FakeStorage(storage)
        var runs = 0
        val reporter = RecordingReporter()
        val worker =
            SyncBackgroundWorker(this.auth, this.storage, { runs++; outcome() }, reporter, budget = 20.seconds)
    }

    private val completed = SyncOutcome.Completed(1, 1, emptyList())

    @Test
    fun `a ready verified user runs the engine and a completed run is a success`() = runTest {
        val setup = Setup(outcome = { completed })

        assertEquals(WorkResult.Success, setup.worker.doWork(emptyMap()))
        assertEquals(1, setup.runs)
    }

    @Test
    fun `an unexpected failure is reported by type and does not crash the worker`() = runTest {
        val setup = Setup(outcome = { throw IllegalStateException("secret@email.com") })

        assertEquals(WorkResult.Success, setup.worker.doWork(emptyMap()))
        assertEquals(listOf("IllegalStateException"), setup.reporter.errors.map { it::class.simpleName })
    }

    @Test
    fun `no session or an unverified e-mail does nothing and does not ask for a retry`() = runTest {
        listOf(AuthState.SignedOut, unverifiedUser()).forEach { state ->
            val setup = Setup(auth = state)

            assertEquals(WorkResult.Success, setup.worker.doWork(emptyMap()))
            assertEquals(0, setup.runs)
        }
    }

    @Test
    fun `a cold start waits for the session and for the database to open`() = runTest {
        val setup = Setup(auth = AuthState.Loading, storage = FinanceStorageState.NoUser, outcome = { completed })

        val result = async { setup.worker.doWork(emptyMap()) }
        runCurrent()
        assertEquals(0, setup.runs)
        setup.auth.state.value = verifiedUser()
        runCurrent()
        assertEquals(0, setup.runs)
        setup.storage.move(FinanceStorageState.Opening)
        runCurrent()
        assertEquals(0, setup.runs)
        setup.storage.move(FinanceStorageState.Ready)

        assertEquals(WorkResult.Success, result.await())
        assertEquals(1, setup.runs)
    }

    @Test
    fun `an unreadable database is a success without running and a failed open asks for a retry`() = runTest {
        val unreadable = Setup(storage = FinanceStorageState.Unreadable)
        val failed = Setup(storage = FinanceStorageState.Failed)

        assertEquals(WorkResult.Success, unreadable.worker.doWork(emptyMap()))
        assertEquals(WorkResult.Retry, failed.worker.doWork(emptyMap()))
        assertEquals(0, unreadable.runs + failed.runs)
    }

    @Test
    fun `outcomes that the next period cannot fix are a success and transient ones are a retry`() = runTest {
        val success = listOf(
            SyncOutcome.EmailNotVerified,
            SyncOutcome.UpdateRequired,
            SyncOutcome.SessionInvalid,
            SyncOutcome.OwnerChanged,
            SyncOutcome.RateLimited(30.seconds),
        )
        val retry = listOf(
            SyncOutcome.Offline,
            SyncOutcome.ServerError,
            SyncOutcome.StorageUnavailable,
            SyncOutcome.Interrupted,
        )

        success.forEach { assertEquals(WorkResult.Success, Setup(outcome = { it }).worker.doWork(emptyMap())) }
        retry.forEach { assertEquals(WorkResult.Retry, Setup(outcome = { it }).worker.doWork(emptyMap())) }
    }

    @Test
    fun `without internet the real engine sends nothing and the worker asks for a retry`() = runTest {
        val device = SyncDevice(FakeSyncServer())
        device.store.categories.save(category("c1"))
        device.online = false
        val worker = SyncBackgroundWorker(
            FakeAuth(verifiedUser()),
            FakeStorage(FinanceStorageState.Ready),
            { device.engine() },
            RecordingReporter(),
            budget = 20.seconds,
        )

        assertEquals(WorkResult.Retry, worker.doWork(emptyMap()))
        assertTrue(device.remote.pushes.isEmpty())
        assertTrue(device.remote.pulls.isEmpty())
    }

    @Test
    fun `a run longer than the budget is cancelled and asks for a retry`() = runTest {
        var cancelled = false
        val setup = Setup(outcome = {
            try {
                delay(60.seconds)
                completed
            } catch (error: kotlin.coroutines.cancellation.CancellationException) {
                cancelled = true
                throw error
            }
        })

        val result = async { setup.worker.doWork(emptyMap()) }
        advanceTimeBy(19.seconds)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2.seconds)

        assertEquals(WorkResult.Retry, result.await())
        assertTrue(cancelled)
    }
}
