package app.velor.core.data.memory

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import app.velor.core.testing.finance.FinanceDevice
import app.velor.core.testing.finance.FinanceStorageContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Instant

private fun dispatchers(dispatcher: CoroutineDispatcher) = object : DispatcherProvider {
    override val io = dispatcher
    override val main = dispatcher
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
}
