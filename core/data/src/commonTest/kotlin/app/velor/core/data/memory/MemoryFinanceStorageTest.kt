package app.velor.core.data.memory

import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.ServerWrites
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import app.velor.core.testing.finance.FinanceDevice
import app.velor.core.testing.finance.FinanceStorageContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private fun dispatchers(dispatcher: CoroutineDispatcher) = object : DispatcherProvider {
    override val io = dispatcher
    override val default = dispatcher
}

class MemoryFinanceStorageTest : FinanceStorageContract() {

    override fun device(auth: AuthRepository): FinanceDevice {
        val storage = MemoryFinanceStorage(auth, dispatchers(Dispatchers.Default))
        val series = MemoryTransactionSeriesRepository(storage)
        return FinanceDevice(
            storage = storage,
            store = MemorySyncLocalStore(storage, series),
            accounts = MemoryFinancialAccountRepository(storage),
            categories = MemoryCategoryRepository(storage),
            transactions = MemoryFinancialTransactionRepository(storage),
            series = series,
            data = MemoryFinanceDataRepository(storage),
            tags = MemoryTagRepository(storage),
            ledger = MemoryLedgerReadingRepository(storage),
        )
    }
}

class MemoryFinanceStorageLifecycleTest {

    private val category = Category(
        "c1", "Category", "CA", CategoryFlow.EXPENSE,
        createdAt = Instant.fromEpochMilliseconds(1), updatedAt = Instant.fromEpochMilliseconds(1),
    )

    @Test
    fun theDataIsNotKeptOnTheDevice() = runTest {
        val storage = MemoryFinanceStorage(
            FakeStorageAuthRepository("user"),
            dispatchers(UnconfinedTestDispatcher(testScheduler)),
        )

        assertFalse(storage.keepsDataOnDevice)
    }

    @Test
    fun erasingTheCurrentUserDropsEverythingAndRefusesCalls() = runTest {
        val storage = MemoryFinanceStorage(
            FakeStorageAuthRepository("user"),
            dispatchers(UnconfinedTestDispatcher(testScheduler)),
        )
        val categories = MemoryCategoryRepository(storage)
        categories.upsert(category)
        storage.erase("another")
        assertEquals(1, categories.observeAll().first().size)
        storage.erase("user")
        assertEquals(FinanceStorageState.NoUser, storage.state.value)
        assertFailsWith<FinanceStorageUnavailableException> { categories.get("c1") }
    }

    @Test
    fun signingOutDropsTheDataAlsoForTheSameUser() = runTest {
        val auth = FakeStorageAuthRepository("user")
        val storage = MemoryFinanceStorage(auth, dispatchers(UnconfinedTestDispatcher(testScheduler)))
        val categories = MemoryCategoryRepository(storage)
        categories.upsert(category)
        auth.signOut()
        auth.use("user")
        assertTrue(categories.observeAll().first().isEmpty())
    }

    @Test
    fun anOwnerFromBeforeSigningOutIsRefusedAfterTheSameUserSignsInAgain() = runTest {
        val auth = FakeStorageAuthRepository("user")
        val storage = MemoryFinanceStorage(auth, dispatchers(UnconfinedTestDispatcher(testScheduler)))
        val store = MemorySyncLocalStore(storage, MemoryTransactionSeriesRepository(storage))
        val old = store.owner()
        auth.signOut()
        auth.use("user")
        assertEquals(old, store.owner())
        assertNull(store.applyFromServer(old, SyncIds()) { ServerDecision(ServerWrites(cursor = "late"), Unit) })
        assertNull(store.confirmSent(old, SentRows()))
        assertFalse(store.recordSuccess(old, Instant.fromEpochMilliseconds(1)))
        assertFalse(store.recordFailure(old, Instant.fromEpochMilliseconds(1), "NETWORK"))
        assertNull(store.readState().cursor)
        assertNull(store.readState().lastAttemptAt)
    }

    @Test
    fun anImportSurvivesAReloadOfTheSameUserButNotASignOut() = runTest {
        val auth = FakeStorageAuthRepository("user")
        val storage = MemoryFinanceStorage(auth, dispatchers(UnconfinedTestDispatcher(testScheduler)))
        val data = MemoryFinanceDataRepository(storage)
        val owner = data.readSnapshot().owner
        val nothing = ImportWrites(at = Instant.fromEpochMilliseconds(1))

        auth.load()
        auth.use("user")
        assertEquals(Unit, data.importData(owner) { ImportDecision(nothing, Unit) })

        auth.signOut()
        auth.use("user")
        assertNull(data.importData(owner) { ImportDecision(nothing, Unit) })
    }

    @Test
    fun aCallMadeWhileOpeningWaitsForTheUser() = runTest {
        val auth = FakeStorageAuthRepository("user")
        auth.load()
        val storage = MemoryFinanceStorage(auth, dispatchers(UnconfinedTestDispatcher(testScheduler)))
        val categories = MemoryCategoryRepository(storage)
        val write = launch { categories.upsert(category) }
        runCurrent()
        assertFalse(write.isCompleted)
        auth.use("user")
        write.join()
        assertEquals(listOf("c1"), categories.observeAll().first().map { it.id })
    }

    @Test
    fun loadingFollowedByTheSameUserKeepsTheData() = runTest {
        val auth = FakeStorageAuthRepository("user")
        val storage = MemoryFinanceStorage(auth, dispatchers(UnconfinedTestDispatcher(testScheduler)))
        val categories = MemoryCategoryRepository(storage)
        categories.upsert(category)
        auth.load()
        assertEquals(FinanceStorageState.Opening, storage.state.value)
        auth.use("user")
        assertEquals(listOf("c1"), categories.observeAll().first().map { it.id })
    }
}
