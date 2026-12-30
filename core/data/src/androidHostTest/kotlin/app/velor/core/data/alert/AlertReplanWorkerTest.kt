package app.velor.core.data.alert

import app.velor.core.data.background.WorkResult
import app.velor.core.data.sync.FakeAuth
import app.velor.core.data.sync.FakeStorage
import app.velor.core.data.sync.unverifiedUser
import app.velor.core.data.sync.verifiedUser
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.model.auth.AuthState
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AlertReplanWorkerTest {

    private class Setup(
        auth: AuthState = verifiedUser(),
        storage: FinanceStorageState = FinanceStorageState.Ready,
        var replan: suspend () -> Unit = {},
    ) {
        val auth = FakeAuth(auth)
        val storage = FakeStorage(storage)
        var runs = 0
        val worker = AlertReplanWorker(this.auth, this.storage, { runs++; replan() }, budget = 20.seconds)
    }

    @Test
    fun `a ready verified user has the alerts planned again`() = runTest {
        val setup = Setup()

        assertEquals(WorkResult.Success, setup.worker.doWork())
        assertEquals(1, setup.runs)
        assertEquals(ALERT_REPLAN_WORKER_KEY, setup.worker.key)
    }

    @Test
    fun `no session or an unverified e-mail plans nothing and does not ask for a retry`() = runTest {
        listOf(AuthState.SignedOut, unverifiedUser()).forEach { state ->
            val setup = Setup(auth = state)

            assertEquals(WorkResult.Success, setup.worker.doWork())
            assertEquals(0, setup.runs)
        }
    }

    @Test
    fun `a cold start waits for the session and for the database to open`() = runTest {
        val setup = Setup(auth = AuthState.Loading, storage = FinanceStorageState.NoUser)

        val result = async { setup.worker.doWork() }
        runCurrent()
        setup.auth.state.value = verifiedUser()
        runCurrent()
        setup.storage.move(FinanceStorageState.Opening)
        runCurrent()
        assertEquals(0, setup.runs)
        setup.storage.move(FinanceStorageState.Ready)

        assertEquals(WorkResult.Success, result.await())
        assertEquals(1, setup.runs)
    }

    @Test
    fun `an unreadable database is a success without planning`() = runTest {
        val setup = Setup(storage = FinanceStorageState.Unreadable)

        assertEquals(WorkResult.Success, setup.worker.doWork())
        assertEquals(0, setup.runs)
    }

    @Test
    fun `a database that failed to open and a failed planning ask for a retry`() = runTest {
        val closed = Setup(storage = FinanceStorageState.Failed)
        val broken = Setup(replan = { throw IllegalStateException() })

        assertEquals(WorkResult.Retry, closed.worker.doWork())
        assertEquals(WorkResult.Retry, broken.worker.doWork())
        assertEquals(0, closed.runs)
    }

    @Test
    fun `a planning longer than the budget is cancelled and asks for a retry`() = runTest {
        var cancelled = false
        val setup = Setup(replan = {
            try {
                delay(60.seconds)
            } catch (error: CancellationException) {
                cancelled = true
                throw error
            }
        })

        val result = async { setup.worker.doWork() }
        advanceTimeBy(19.seconds)
        runCurrent()
        assertFalse(result.isCompleted)
        advanceTimeBy(2.seconds)

        assertEquals(WorkResult.Retry, result.await())
        assertTrue(cancelled)
    }
}
