package app.velor.core.data.repository

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.memory.MemoryFinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.PrincipalCurrencyRepository
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WebUserDataEraserTest {

    private val steps = mutableListOf<String>()
    private val auth = FakeStorageAuthRepository("user")

    private lateinit var storage: MemoryFinanceStorage

    private inner class Snapshots : LastAccessSnapshotRepository {
        val gate = CompletableDeferred<Unit>()
        var saves = 0

        override suspend fun getSnapshot(): LastAccessSnapshot? = null

        override suspend fun save(snapshot: LastAccessSnapshot) {
            saves++
            gate.await()
            steps += "saved"
        }

        override suspend fun clear() = Unit

        override suspend fun clearOf(userId: String) {
            steps += "snapshot of $userId, storage ${storage.state.value}"
        }
    }

    private inner class Currency(private val failure: Exception?) : PrincipalCurrencyRepository {
        override fun observe(): Flow<String> = MutableStateFlow("BRL")

        override suspend fun set(currency: String) = Unit

        override suspend fun clearOf(userId: String) {
            steps += "currency of $userId"
            failure?.let { throw it }
        }
    }

    private fun TestScope.eraser(snapshots: Snapshots, failure: Exception? = null): WebUserDataEraser {
        val dispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatcherProvider {
            override val io = dispatcher
            override val main = dispatcher
            override val default = dispatcher
        }
        storage = MemoryFinanceStorage(auth, dispatchers)
        val ledger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(FakeFinancialAccountRepository(), FakeFinancialTransactionRepository()),
            FakeFinanceClock(),
            dispatcher,
        )
        val recorder = RecordLastAccessUseCase(ledger, snapshots, auth, dispatcher)
        backgroundScope.launch { recorder() }
        return WebUserDataEraser(storage, recorder, snapshots, Currency(failure))
    }

    @Test
    fun `GIVEN a save in progress WHEN erasing THEN it waits and then drops storage snapshot and currency`() =
        runTest {
            val snapshots = Snapshots()
            val eraser = eraser(snapshots)
            testScheduler.advanceTimeBy(2_000)
            testScheduler.runCurrent()
            assertEquals(1, snapshots.saves)

            val erasing = launch { eraser.erase("user") }
            testScheduler.runCurrent()
            assertTrue(steps.isEmpty())
            assertEquals(FinanceStorageState.Ready, storage.state.value)
            snapshots.gate.complete(Unit)
            erasing.join()

            assertEquals(
                listOf("saved", "snapshot of user, storage ${FinanceStorageState.NoUser}", "currency of user"),
                steps,
            )
        }

    @Test
    fun `GIVEN the currency fails WHEN erasing THEN the data is already gone and the failure is thrown`() = runTest {
        val eraser = eraser(Snapshots(), failure = IllegalStateException("store"))
        advanceUntilIdle()

        assertFailsWith<IllegalStateException> { eraser.erase("user") }

        assertEquals(FinanceStorageState.NoUser, storage.state.value)
    }
}
