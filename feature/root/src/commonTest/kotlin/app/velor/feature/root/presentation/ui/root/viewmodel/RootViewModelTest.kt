package app.velor.feature.root.presentation.ui.root.viewmodel

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import app.cash.turbine.test
import app.velor.core.auth.usecase.SignOutUseCase
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.RecordLastAccessUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeStorageAuthRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.interfaces.RootFeatureNavGraph
import app.velor.core.router.model.RootTab
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.testing.BaseTest
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.root.analytic.screen.RootScreenAnalytic
import app.velor.feature.root.presentation.state.DefaultCategoryNameProvider
import app.velor.feature.root.presentation.state.RootDatabaseState
import dev.mokkery.MockMode
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class RootViewModelTest : BaseTest() {

    private data object HomeKey : NavKey
    private data object LaunchKey : NavKey

    private class FakeStorage(initial: FinanceStorageState) : FinanceStorage {
        override val state = MutableStateFlow(initial)
        override val generation = MutableStateFlow(0L)
        override val keepsDataOnDevice = true
        var retries = 0
        var recoveries = 0
        var recoverResult = true

        override suspend fun retry() {
            retries++
        }

        override suspend fun recoverUnreadable(): Boolean {
            recoveries++
            return recoverResult
        }
    }

    private class FakeCategories : CategoryRepository {
        val inserts = mutableListOf<List<Category>>()

        override fun observeAll(): Flow<List<Category>> = flowOf(emptyList())

        override suspend fun get(id: String): Category? = null

        override suspend fun upsert(category: Category) = Unit

        override suspend fun insertMissing(categories: List<Category>) {
            inserts += categories
        }

        override suspend fun delete(id: String, deletedAt: Instant) = Unit

        override suspend fun restore(id: String, restoredAt: Instant) = Unit
    }

    private object NoSnapshots : LastAccessSnapshotRepository {
        override suspend fun getSnapshot(): LastAccessSnapshot? = null

        override suspend fun save(snapshot: LastAccessSnapshot) = Unit

        override suspend fun clear() = Unit
    }

    private class FakeGraph(
        override val tabs: List<RootTab> = emptyList(),
        private val launchKeys: Map<TransactionEntryKind, NavKey> = emptyMap(),
    ) : RootFeatureNavGraph {
        override fun launchNavKey(kind: TransactionEntryKind) = launchKeys[kind]

        override fun EntryProviderScope<NavKey>.registerEntries() = Unit

        override fun PolymorphicModuleBuilder<NavKey>.registerNavKeys() = Unit
    }

    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val authRepository = mock<AuthRepository>(MockMode.autoUnit)
    private val categories = FakeCategories()
    private val clock = object : FinanceClock {
        override fun today() = LocalDate(2026, 12, 19)
        override fun now() = Instant.fromEpochSeconds(0)
        override fun observeToday() = flowOf(today())
    }
    private val ids = object : IdGenerator {
        override fun newId() = "id"
        override fun categoryId(systemKey: String) = "category-$systemKey"
        override fun occurrenceId(seriesId: String, month: YearMonth) = "$seriesId@$month"
    }
    private val seed = SeedDefaultCategoriesUseCase(categories = categories, ids = ids, clock = clock)
    private val occurrences = FakeFinancialTransactionRepository()
    private val monthlySeries = FakeTransactionSeriesRepository(
        listOf(
            TransactionSeries(
                id = "rent",
                kind = SeriesKind.MONTHLY,
                accountId = "a",
                categoryId = "c",
                amountCents = -100_000L,
                startDate = LocalDate(2026, 12, 5),
                createdAt = Instant.fromEpochSeconds(0),
                updatedAt = Instant.fromEpochSeconds(0),
            ),
        ),
        transactions = occurrences,
    )
    private val complete = CompleteMonthlyOccurrencesUseCase(monthlySeries, clock, ids)

    private fun viewModel(
        storage: FakeStorage,
        graphs: List<RootFeatureNavGraph> = emptyList(),
        online: Boolean = true,
    ) = RootViewModel(
        analyticSender = analyticSender,
        navGraphs = graphs,
        financeStorage = storage,
        seedDefaultCategoriesUseCase = seed,
        completeMonthlyOccurrences = complete,
        clock = clock,
        signOutUseCase = SignOutUseCase(authRepository),
        defaultCategoryNames = DefaultCategoryNameProvider { DefaultCategory.entries.associateWith { it.key } },
        asyncTaskUtils = AsyncTaskUtils(analyticSender, RootScreenAnalytic),
        recordLastAccess = RecordLastAccessUseCase(
            observeLedger = ObserveLedgerUseCase(
                FakeLedgerReadingRepository(FakeFinancialAccountRepository(), occurrences),
                clock,
                UnconfinedTestDispatcher(),
            ),
            snapshots = NoSnapshots,
            authRepository = FakeStorageAuthRepository("user-1"),
            dispatcher = UnconfinedTestDispatcher(),
        ),
        syncAttention = emptyFlow(),
        isOnline = { online },
    )

    @Test
    fun `GIVEN the storage changes WHEN observing THEN each state maps to the screen state`() {
        val storage = FakeStorage(FinanceStorageState.NoUser)
        val viewModel = viewModel(storage)

        assertEquals(RootDatabaseState.Opening, viewModel.uiState.value.database)
        storage.state.value = FinanceStorageState.Failed
        assertEquals(RootDatabaseState.Failed, viewModel.uiState.value.database)
        storage.state.value = FinanceStorageState.Unreadable
        assertEquals(RootDatabaseState.Unreadable, viewModel.uiState.value.database)
        storage.state.value = FinanceStorageState.Ready
        assertEquals(RootDatabaseState.Ready, viewModel.uiState.value.database)
    }

    @Test
    fun `GIVEN the storage becomes ready WHEN observing THEN the default categories are seeded on every opening`() {
        val storage = FakeStorage(FinanceStorageState.Opening)
        viewModel(storage)

        assertTrue(categories.inserts.isEmpty())
        storage.state.value = FinanceStorageState.Ready
        assertEquals(DefaultCategory.entries.map { it.key }, categories.inserts.single().map { it.name })
        storage.state.value = FinanceStorageState.Opening
        storage.state.value = FinanceStorageState.Ready
        assertEquals(2, categories.inserts.size)
    }

    @Test
    fun `GIVEN a monthly series WHEN the storage becomes ready THEN the missing occurrences are created once`() {
        val storage = FakeStorage(FinanceStorageState.NoUser)
        viewModel(storage)
        assertTrue(occurrences.stored.isEmpty())

        storage.state.value = FinanceStorageState.Ready
        val created = occurrences.stored.map { it.id }
        storage.state.value = FinanceStorageState.Opening
        storage.state.value = FinanceStorageState.Ready

        assertEquals(12, created.size)
        assertEquals(created, occurrences.stored.map { it.id })
    }

    @Test
    fun `GIVEN a failed storage WHEN retrying THEN asks the storage to open again`() {
        val storage = FakeStorage(FinanceStorageState.Failed)

        viewModel(storage).retryDatabase()

        assertEquals(1, storage.retries)
    }

    @Test
    fun `GIVEN an unreadable storage WHEN recovering THEN it only happens after the confirmation`() {
        val storage = FakeStorage(FinanceStorageState.Unreadable)
        val viewModel = viewModel(storage)

        viewModel.confirmRecoverDatabase()
        assertEquals(0, storage.recoveries)
        viewModel.requestRecoverDatabase()
        assertTrue(viewModel.uiState.value.recoverConfirmVisible)
        viewModel.dismissRecoverDatabase()
        assertFalse(viewModel.uiState.value.recoverConfirmVisible)
        viewModel.requestRecoverDatabase()
        viewModel.confirmRecoverDatabase()

        assertEquals(1, storage.recoveries)
        assertFalse(viewModel.uiState.value.recoverConfirmVisible)
    }

    @Test
    fun `GIVEN an unreadable storage and no internet WHEN restoring THEN it warns and keeps the old file in place`() =
        runTest {
            val storage = FakeStorage(FinanceStorageState.Unreadable)
            val viewModel = viewModel(storage, online = false)

            viewModel.uiEvent.test {
                viewModel.requestRecoverDatabase()
                viewModel.confirmRecoverDatabase()
                assertEquals(RootUiEvent.RestoreOffline, awaitItem())
            }

            assertEquals(0, storage.recoveries)
            assertFalse(viewModel.uiState.value.recoverConfirmVisible)
        }

    @Test
    fun `GIVEN a readable storage WHEN asking to recover THEN the confirmation does not open`() {
        val viewModel = viewModel(FakeStorage(FinanceStorageState.Ready))

        viewModel.requestRecoverDatabase()

        assertFalse(viewModel.uiState.value.recoverConfirmVisible)
    }

    @Test
    fun `GIVEN the old file cannot be set aside WHEN confirming THEN reports the failure`() = runTest {
        val storage = FakeStorage(FinanceStorageState.Unreadable).apply { recoverResult = false }
        val viewModel = viewModel(storage)

        viewModel.uiEvent.test {
            viewModel.requestRecoverDatabase()
            viewModel.confirmRecoverDatabase()
            assertEquals(RootUiEvent.RecoverDatabaseFailed, awaitItem())
        }
    }

    @Test
    fun `GIVEN registered graphs WHEN created THEN exposes their tabs and the launch screen`() {
        val graphs = listOf(
            FakeGraph(tabs = listOf(RootTab(RootTabSlot.HOME, HomeKey))),
            FakeGraph(launchKeys = mapOf(TransactionEntryKind.EXPENSE to LaunchKey)),
        )

        val state = viewModel(FakeStorage(FinanceStorageState.NoUser), graphs = graphs).uiState.value

        assertEquals(listOf(RootTab(RootTabSlot.HOME, HomeKey)), state.tabs)
        assertEquals(listOf(TransactionEntryKind.EXPENSE), state.launchKinds)
    }

    @Test
    fun `GIVEN no graph declares a launch screen WHEN created THEN the primary action is absent`() {
        val state = viewModel(FakeStorage(FinanceStorageState.NoUser), graphs = listOf(FakeGraph())).uiState.value

        assertTrue(state.launchKinds.isEmpty())
    }

    @Test
    fun `GIVEN a problem state WHEN signing out THEN the session is closed`() = runTest {
        viewModel(FakeStorage(FinanceStorageState.Failed)).signOut()

        verifySuspend { authRepository.signOut() }
    }
}
