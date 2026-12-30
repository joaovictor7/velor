package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.OccurrencePayment
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.earliestMonthlyStart
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase

class TransactionEditViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(testAccount("a", "Alfa"), testAccount("b", "Beta"), testAccount("old", "Antiga", archived = true)),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            testCategory("food"),
            testCategory("pay", CategoryFlow.INCOME),
            testCategory("other", systemKey = "other_expense"),
        ),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val institutions = FakeInstitutionRepository()
    private val ids = SequentialIdGenerator()

    private fun seriesViewModel(
        id: String,
        scope: SeriesScope,
        accounts: FinancialAccountRepository = this.accounts,
        entryId: String? = null,
    ) = viewModel(TransactionEditNavKey(transactionId = id, entryId = entryId, editsSeries = true), accounts)
        .also { if (scope != SeriesScope.THIS_ONLY) it.selectScope(scope) }

    private fun viewModel(
        key: TransactionEditNavKey = TransactionEditNavKey(),
        accounts: FinancialAccountRepository = this.accounts,
        categories: FakeCategoryRepository = this.categories,
        institutions: FakeInstitutionRepository = this.institutions,
        awaitFirstSync: suspend (Long) -> Unit = {},
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = TransactionEditViewModel(
        key = key,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        institutions = institutions,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
            awaitFirstSync = awaitFirstSync,
        ),
        seriesRepository = seriesRepository,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock, tags = FakeTagRepository()),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        createSeries = CreateSeriesUseCase(
            seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
        ),
        undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, transactions, clock),
        editSeries = EditSeriesOccurrenceUseCase(
            seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
        ),
        convertToSeries = ConvertToSeriesUseCase(
            seriesRepository,
            transactions,
            accounts,
            categories,
            clock,
            SequentialIdGenerator(),
            tags = FakeTagRepository(),
        ),
        editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, transactions)),
        observeTags = ObserveTagsUseCase(FakeTagRepository()),
        saveTag = SaveTagUseCase(FakeTagRepository(), clock, ids),
        messenger = messenger,
        clock = clock,
        ids = ids,
        interpretQuickEntry = InterpretQuickEntryUseCase(),
        quickEntryContext = GetQuickEntryContextUseCase(
            accounts, categories, transactions, clock, Dispatchers.Unconfined,
        ),
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        savedState = savedState,
    )

    private fun TransactionEditViewModel.type(digits: String) =
        digits.forEach { typeKey("$it") }

    @Test
    fun `GIVEN the first sync running WHEN a new entry opens THEN it waits and opens with the accounts that came`() =
        runTest {
            val arriving = FakeFinancialAccountRepository(emptyList())
            val firstSync = CompletableDeferred<Unit>()
            val vm = viewModel(accounts = arriving, awaitFirstSync = { firstSync.await() })

            assertEquals(EntryStatus.Loading, vm.uiState.value.status)

            arriving.upsert(testAccount("a", "Alfa"))

            assertEquals(EntryStatus.Loading, vm.uiState.value.status)

            firstSync.complete(Unit)

            assertEquals(EntryStatus.Ready, vm.uiState.value.status)
            assertEquals("a", vm.uiState.value.form.accountId)
        }

    @Test
    fun `GIVEN a new entry WHEN opened THEN it starts today as paid on the first active account`() {
        val state = viewModel().uiState.value

        assertEquals(EntryStatus.Ready, state.status)
        assertEquals(TEST_TODAY, state.form.date)
        assertTrue(state.form.settled)
        assertEquals("a", state.form.accountId)
        assertFalse(state.dirty)
        assertTrue(state.selectableAccounts.none { it.archived })
    }

    @Test
    fun `GIVEN a new expense WHEN not loaded yet THEN its type is already known`() {
        val firstSync = CompletableDeferred<Unit>()
        val state = viewModel(
            TransactionEditNavKey(kind = TransactionEntryKind.EXPENSE),
            awaitFirstSync = { firstSync.await() },
        ).uiState.value

        assertEquals(EntryStatus.Loading, state.status)
        assertEquals(TransactionType.EXPENSE, state.form.type)
        assertTrue(state.typeKnownOnOpen)
    }

    @Test
    fun `GIVEN a new income WHEN not loaded yet THEN its type is already known`() {
        val firstSync = CompletableDeferred<Unit>()
        val state = viewModel(
            TransactionEditNavKey(kind = TransactionEntryKind.INCOME),
            awaitFirstSync = { firstSync.await() },
        ).uiState.value

        assertEquals(EntryStatus.Loading, state.status)
        assertEquals(TransactionType.INCOME, state.form.type)
        assertTrue(state.typeKnownOnOpen)
    }

    @Test
    fun `GIVEN a new transfer WHEN not loaded yet THEN its type is already known`() {
        val firstSync = CompletableDeferred<Unit>()
        val state = viewModel(
            TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER),
            awaitFirstSync = { firstSync.await() },
        ).uiState.value

        assertEquals(EntryStatus.Loading, state.status)
        assertEquals(TransactionType.TRANSFER, state.form.type)
        assertTrue(state.typeKnownOnOpen)
    }

    @Test
    fun `GIVEN a stored entry being edited WHEN not loaded yet THEN its type is not known`() = runTest {
        transactions.upsert(testTransaction("t1", accountId = "a", type = TransactionType.INCOME))
        val firstSync = CompletableDeferred<Unit>()
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"), awaitFirstSync = { firstSync.await() })

        assertEquals(EntryStatus.Loading, vm.uiState.value.status)
        assertFalse(vm.uiState.value.typeKnownOnOpen)

        firstSync.complete(Unit)

        assertEquals(TransactionType.INCOME, vm.uiState.value.form.type)
        assertFalse(vm.uiState.value.typeKnownOnOpen)
    }

    @Test
    fun `GIVEN a duplicate WHEN not loaded yet THEN its type is not known`() = runTest {
        transactions.upsert(testTransaction("t1", accountId = "a", type = TransactionType.INCOME))
        val firstSync = CompletableDeferred<Unit>()
        val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"), awaitFirstSync = { firstSync.await() })

        assertEquals(EntryStatus.Loading, vm.uiState.value.status)
        assertFalse(vm.uiState.value.typeKnownOnOpen)

        firstSync.complete(Unit)

        assertEquals(TransactionType.INCOME, vm.uiState.value.form.type)
        assertFalse(vm.uiState.value.typeKnownOnOpen)
    }

    @Test
    fun `GIVEN shortcut arguments WHEN opened THEN the account and the type are preselected`() {
        val state =
            viewModel(TransactionEditNavKey(accountId = "b", kind = TransactionEntryKind.TRANSFER)).uiState.value

        assertEquals("b", state.form.accountId)
        assertEquals(TransactionType.TRANSFER, state.form.type)
        assertEquals("a", state.form.counterAccountId)
    }

    @Test
    fun `GIVEN a typed entry WHEN the type changes THEN the amount stays and each flow keeps its category`() {
        val vm = viewModel()
        vm.type("1500")
        vm.selectCategory("food")

        vm.setType(TransactionType.INCOME)
        assertEquals(1_500L, vm.uiState.value.form.amount.magnitudeCents)
        assertNull(vm.uiState.value.form.categoryId)
        vm.setType(TransactionType.EXPENSE)

        assertEquals("food", vm.uiState.value.form.categoryId)
    }

    @Test
    fun `GIVEN a future date WHEN picked THEN the entry turns pending and paid again on today`() {
        val vm = viewModel()

        vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))
        assertFalse(vm.uiState.value.form.settled)
        vm.setSettled(true)
        assertFalse(vm.uiState.value.form.settled)
        vm.setDate(TEST_TODAY)

        assertTrue(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a zero amount or no category WHEN saving THEN the errors show and nothing is written`() {
        val vm = viewModel()

        vm.save()

        assertTrue(vm.uiState.value.amountError)
        assertTrue(vm.uiState.value.categoryError)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a valid entry WHEN saved THEN one write and a toast whose undo deletes it`() = runTest {
        val vm = viewModel()
        vm.type("2500")
        vm.selectCategory("food")

        vm.save()
        vm.save()

        assertEquals(1, transactions.stored.size)
        assertEquals(-2_500L, transactions.stored.single().amountCents)
        assertTrue(vm.uiState.value.formStatus.closed)
        assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
        messenger.shown.single().undo!!.invoke()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a stored entry with a deleted category WHEN edited THEN it shows Outros and keeps the original category`() =
        runTest {
            transactions.upsert(testTransaction("t1", categoryId = "gone", amountCents = -900L))
            val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
            assertEquals("other", vm.uiState.value.form.categoryId)
            assertTrue(vm.uiState.value.form.amount.prefilled)

            vm.type("1200")
            vm.save()

            assertEquals(-1_200L, transactions.get("t1")!!.amountCents)
            assertEquals("gone", transactions.get("t1")!!.categoryId)
            messenger.shown.single().undo!!.invoke()
            assertEquals(-900L, transactions.get("t1")!!.amountCents)
            assertEquals("gone", transactions.get("t1")!!.categoryId)
        }

    @Test
    fun `GIVEN a duplicate WHEN opened THEN it is a new entry dated today and series entries are not editable`() = runTest {
        transactions.upsert(testTransaction("t1", amountCents = -900L))
        transactions.upsert(testTransaction("s1", seriesId = "s"))

        val duplicate = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
        val blocked = viewModel(TransactionEditNavKey(transactionId = "s1"))

        assertTrue(duplicate.uiState.value.isNew)
        assertEquals(900L, duplicate.uiState.value.form.amount.magnitudeCents)
        assertEquals(EntryStatus.NotEditable, blocked.uiState.value.status)
    }

    @Test
    fun `GIVEN no active account WHEN opened THEN the state asks for an account and a transfer needs two`() {
        val empty = FakeFinancialAccountRepository(listOf(testAccount("old", archived = true)))
        val single = FakeFinancialAccountRepository(listOf(testAccount("a")))
        fun open(repository: FakeFinancialAccountRepository, key: TransactionEditNavKey) = viewModel(key, repository)

        assertEquals(EntryStatus.NoAccounts, open(empty, TransactionEditNavKey()).uiState.value.status)
        val transfer = open(single, TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER))
        assertTrue(transfer.uiState.value.transferBlocked)
        transfer.type("100")
        transfer.save()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a category created on the way WHEN it appears in the repository THEN it is selected`() = runTest {
        val vm = viewModel()
        vm.setPicker(EntryPicker.Category)
        vm.createCategory()
        val newId = "id-2"

        categories.upsert(
            Category(newId, "Pets", "PT", CategoryFlow.EXPENSE, createdAt = TEST_NOW, updatedAt = TEST_NOW),
        )

        assertEquals(newId, vm.uiState.value.form.categoryId)
    }

    @Test
    fun `GIVEN a new entry WHEN a negative amount arrives THEN it stays positive`() {
        val vm = viewModel()

        vm.setAmount(AmountInput.of(-500L))

        assertEquals(500L, vm.uiState.value.form.amount.cents)
    }

    @Test
    fun `GIVEN no amount WHEN saving THEN the amount error is shown until one is typed`() {
        val vm = viewModel()
        vm.selectCategory("food")

        vm.save()

        assertTrue(vm.uiState.value.amountError)
        assertEquals(EntryField.Amount, vm.uiState.value.errorFocus?.field)
        assertTrue(transactions.stored.isEmpty())
        vm.type("500")
        assertFalse(vm.uiState.value.amountError)
    }

    @Test
    fun `GIVEN a typed amount WHEN saving THEN the entry is saved`() {
        val vm = viewModel()
        vm.type("500")
        vm.selectCategory("food")

        vm.save()

        assertEquals(listOf(-500L), transactions.stored.map { it.amountCents })
    }

    @Test
    fun `GIVEN a typed amount WHEN a visible field is missing THEN the error is flagged`() {
        val vm = viewModel()
        vm.type("500")

        vm.save()

        assertTrue(vm.uiState.value.categoryError)
        assertEquals(EntryField.Category, vm.uiState.value.errorFocus?.field)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN an invalid installment count WHEN saving THEN the options open on it`() {
        val vm = viewModel()
        vm.fill("10000", EntryRepeat.Installments)
        vm.setInstallmentCount("1")

        vm.save()

        assertEquals(EntryField.Installments, vm.uiState.value.errorFocus?.field)
        assertTrue(vm.uiState.value.optionsOpen)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a monthly start too old WHEN saving THEN the options open on the repeat`() {
        val vm = viewModel()
        vm.fill("500", EntryRepeat.Monthly)
        vm.setDate(LocalDate(2020, 1, 10))

        vm.save()

        assertEquals(EntryField.Repeat, vm.uiState.value.errorFocus?.field)
        assertTrue(vm.uiState.value.optionsOpen)
        assertTrue(seriesRepository.stored.isEmpty())
    }

    @Test
    fun `GIVEN three active accounts WHEN a transfer is opened THEN the destination is empty and required`() = runTest {
        accounts.upsert(testAccount("c", "Gama"))
        val vm = viewModel(TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER))

        assertNull(vm.uiState.value.form.counterAccountId)
        assertFalse(vm.uiState.value.transferBlocked)
        vm.type("100")
        vm.save()

        assertTrue(vm.uiState.value.counterError)
        assertEquals(EntryField.Counter, vm.uiState.value.errorFocus?.field)
        assertTrue(transactions.stored.isEmpty())
        vm.setPicker(EntryPicker.To)
        vm.selectAccount("b")
        vm.save()

        assertEquals("b", transactions.stored.single().counterAccountId)
    }

    @Test
    fun `GIVEN three active accounts and an empty destination WHEN the origin is picked as destination THEN it is not offered`() =
        runTest {
            accounts.upsert(testAccount("c", "Gama"))
            val vm = viewModel(TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER))

            vm.setPicker(EntryPicker.To)
            assertTrue(vm.uiState.value.pickableAccounts.none { it.id == "a" })
            vm.selectAccount("a")

            assertNull(vm.uiState.value.form.counterAccountId)
            assertEquals(EntryPicker.To, vm.uiState.value.picker)
            vm.selectAccount("b")
            vm.setPicker(EntryPicker.To)
            assertTrue(vm.uiState.value.pickableAccounts.any { it.id == "a" })
            vm.selectAccount("a")
            assertEquals("b", vm.uiState.value.form.accountId)
            assertEquals("a", vm.uiState.value.form.counterAccountId)
        }

    @Test
    fun `GIVEN a duplicate of a transfer whose origin is archived WHEN opened THEN the origin is empty and the destination stays`() =
        runTest {
            transactions.upsert(
                testTransaction(
                    "t1",
                    accountId = "old",
                    type = TransactionType.TRANSFER,
                    counterAccountId = "a",
                    categoryId = null,
                ),
            )

            val form = viewModel(TransactionEditNavKey(duplicateOfId = "t1")).uiState.value.form

            assertNull(form.accountId)
            assertEquals("a", form.counterAccountId)
        }

    @Test
    fun `GIVEN a paid stored entry WHEN the date passes by the future and comes back THEN it is paid again`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))

        vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))
        assertFalse(vm.uiState.value.form.settled)
        vm.setDate(TEST_TODAY.minus(1, DateTimeUnit.DAY))

        assertTrue(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a paid stored entry WHEN the person turns it off before the date moves THEN it stays pending`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))

        vm.setSettled(false)
        vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))
        vm.setDate(TEST_TODAY)

        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a key with an entry id WHEN saved THEN the entry is stored under that id`() {
        val vm = viewModel(TransactionEditNavKey(entryId = "fresh"))
        vm.type("100")
        vm.selectCategory("food")

        vm.save()

        assertEquals("fresh", transactions.stored.single().id)
    }

    @Test
    fun `GIVEN a pending stored entry WHEN its date moves to the past THEN it is not marked as paid`() = runTest {
        val future = TEST_TODAY.plus(10, DateTimeUnit.DAY)
        transactions.upsert(testTransaction("t1", date = future, settled = false))
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))

        vm.setDate(TEST_TODAY.minus(1, DateTimeUnit.DAY))

        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a new entry WHEN the person turned the switch off THEN passing by a future date keeps it off`() {
        val vm = viewModel()

        vm.setSettled(false)
        vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))
        vm.setDate(TEST_TODAY)

        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN today moving back WHEN saving a paid entry THEN it is saved as pending`() = runTest {
        val vm = viewModel()
        vm.type("100")
        vm.selectCategory("food")
        clock.today = TEST_TODAY.minus(1, DateTimeUnit.DAY)

        vm.save()

        assertFalse(vm.uiState.value.form.settled)
        assertFalse(transactions.stored.single().settled)
    }

    @Test
    fun `GIVEN a duplicate of an archived account entry WHEN opened THEN it moves to an active account`() = runTest {
        transactions.upsert(
            testTransaction("t1", accountId = "old", excludedFromTotals = true),
        )

        val state = viewModel(TransactionEditNavKey(duplicateOfId = "t1")).uiState.value

        assertEquals("a", state.form.accountId)
        assertTrue(state.form.excludedFromTotals)
    }

    @Test
    fun `GIVEN a transfer between an active and an archived account WHEN edited THEN it is not blocked and swaps`() =
        runTest {
            val single = FakeFinancialAccountRepository(listOf(testAccount("a"), testAccount("old", archived = true)))
            transactions.upsert(
                testTransaction(
                    "t1",
                    categoryId = null,
                    type = TransactionType.TRANSFER,
                    counterAccountId = "old",
                ),
            )
            val vm = viewModel(TransactionEditNavKey(transactionId = "t1"), single)

            assertFalse(vm.uiState.value.transferBlocked)
            vm.swapAccounts()
            vm.setDescription("troca")
            vm.save()

            assertEquals("old", transactions.get("t1")!!.accountId)
            assertEquals("a", transactions.get("t1")!!.counterAccountId)
        }

    @Test
    fun `GIVEN a stored entry that disappeared WHEN saving THEN the state is not found and nothing is dirty`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
        vm.setDescription("novo")
        assertTrue(vm.uiState.value.dirty)
        transactions.delete("t1", TEST_NOW)

        vm.save()

        assertEquals(EntryStatus.NotFound, vm.uiState.value.status)
        assertFalse(vm.uiState.value.dirty)
    }

    @Test
    fun `GIVEN the category picker closed WHEN asking for a new category THEN nothing is opened`() = runTest {
        val vm = viewModel()
        val events = mutableListOf<TransactionEditUiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiEvent.toList(events) }

        vm.createCategory()
        vm.setPicker(EntryPicker.Category)
        vm.createCategory()
        vm.createCategory()

        assertEquals(1, events.size)
    }

    @Test
    fun `GIVEN no account WHEN one is created on the way THEN the form opens with it selected`() = runTest {
        val empty = FakeFinancialAccountRepository()
        val vm = viewModel(accounts = empty)
        assertEquals(EntryStatus.NoAccounts, vm.uiState.value.status)

        vm.createAccount()
        empty.upsert(testAccount("id-2", "Nova"))

        assertEquals(EntryStatus.Ready, vm.uiState.value.status)
        assertEquals("id-2", vm.uiState.value.form.accountId)
    }

    private fun TransactionEditViewModel.fill(digits: String, repeat: EntryRepeat? = null) {
        type(digits)
        selectCategory("food")
        repeat?.let { setRepeat(it) }
    }

    @Test
    fun `GIVEN a total in three installments WHEN saved THEN the preview is exact and undo removes everything`() =
        runTest {
            val vm = viewModel()
            vm.fill("10000", EntryRepeat.Installments)
            vm.setInstallmentCount("3")

            val plan = (vm.uiState.value.installmentPlan as FinanceResult.Success).value
            assertEquals(listOf(3_334L, 3_333L, 3_333L), plan.parts)
            assertEquals(10_000L, plan.totalCents)
            assertEquals(TEST_TODAY.plus(2, DateTimeUnit.MONTH), plan.lastDate)

            vm.save()
            vm.save()

            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertEquals(listOf(-3_334L, -3_333L, -3_333L), stored.map { it.amountCents })
            assertEquals(TransactionMessage.InstallmentsSaved, messenger.shown.single().message)
            assertTrue(vm.uiState.value.formStatus.closed)
            messenger.shown.single().undo!!.invoke()
            assertTrue(transactions.stored.isEmpty())
            assertTrue(seriesRepository.stored.isEmpty())
        }

    @Test
    fun `GIVEN the value of each installment WHEN saved THEN the total is the value times the count`() = runTest {
        val vm = viewModel()
        vm.fill("3333", EntryRepeat.Installments)
        vm.setInstallmentCount("3")
        vm.setInstallmentMode(InstallmentAmountMode.PerInstallment)

        assertEquals(9_999L, vm.uiState.value.form.installmentTotalCents)
        vm.save()

        assertEquals(listOf(-3_333L, -3_333L, -3_333L), transactions.stored.map { it.amountCents })
    }

    @Test
    fun `GIVEN one or one hundred installments WHEN saving THEN it shows the error and writes nothing`() = runTest {
        val vm = viewModel()
        vm.fill("10000", EntryRepeat.Installments)

        listOf("1", "100", "").forEach { count ->
            vm.setInstallmentCount(count)
            assertEquals(FinanceError.InvalidInstallmentCount, vm.uiState.value.installmentError)
            vm.save()
            assertEquals(EntryField.Installments, vm.uiState.value.errorFocus?.field)
        }
        vm.setInstallmentCount("a9b9c")
        assertEquals("99", vm.uiState.value.form.installmentCount)
        assertNull(vm.uiState.value.installmentError)
        assertTrue(transactions.stored.isEmpty())
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN a total smaller than the count in cents WHEN typed THEN the error says it is too small`() = runTest {
        val vm = viewModel()
        vm.fill("2", EntryRepeat.Installments)
        vm.setInstallmentCount("3")

        assertEquals(FinanceError.AmountTooSmallForInstallments, vm.uiState.value.installmentError)
    }

    @Test
    fun `GIVEN the first installment on day thirty one WHEN previewing THEN the last date follows the short month`() =
        runTest {
            val vm = viewModel()
            vm.fill("10000", EntryRepeat.Installments)
            vm.setInstallmentCount("2")
            vm.setDate(LocalDate(2026, 1, 31))
            vm.setSettled(false)

            val plan = (vm.uiState.value.installmentPlan as FinanceResult.Success).value
            assertEquals(LocalDate(2026, 2, 28), plan.lastDate)
        }

    @Test
    fun `GIVEN an income or a transfer WHEN choosing the repetition THEN installments are not offered`() = runTest {
        val vm = viewModel()
        vm.fill("10000", EntryRepeat.Installments)

        vm.setType(TransactionType.INCOME)
        assertEquals(EntryRepeat.None, vm.uiState.value.form.repeat)
        vm.setRepeat(EntryRepeat.Installments)
        assertEquals(EntryRepeat.None, vm.uiState.value.form.repeat)
        vm.setRepeat(EntryRepeat.Monthly)
        assertEquals(EntryRepeat.Monthly, vm.uiState.value.form.repeat)
        vm.setType(TransactionType.TRANSFER)
        assertEquals(EntryRepeat.None, vm.uiState.value.form.repeat)
        assertFalse(vm.uiState.value.canRepeat)
        vm.setRepeat(EntryRepeat.Monthly)
        assertEquals(EntryRepeat.None, vm.uiState.value.form.repeat)
    }

    @Test
    fun `GIVEN a paid monthly entry WHEN saved THEN twelve occurrences exist and only the first is paid`() = runTest {
        val vm = viewModel()
        vm.fill("5000", EntryRepeat.Monthly)

        vm.save()

        val stored = transactions.stored.sortedBy { it.date }
        assertEquals(12, stored.size)
        assertEquals(TEST_TODAY, stored.first().date)
        assertTrue(stored.first().settled)
        assertTrue(stored.drop(1).all { !it.settled })
        assertEquals(TransactionMessage.MonthlySaved, messenger.shown.single().message)
        messenger.shown.single().undo!!.invoke()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN the first installment unpaid WHEN saved THEN no installment has a payment date`() = runTest {
        val vm = viewModel()
        vm.fill("10000", EntryRepeat.Installments)
        vm.setSettled(false)

        vm.save()

        assertTrue(transactions.stored.all { !it.settled })
    }

    private fun cardAccounts(settleFrom: LocalDate = LocalDate(2026, 1, 1)) = FakeFinancialAccountRepository(
        listOf(
            testAccount("card", "Alfa").copy(settleInstallmentsFrom = settleFrom, statementClosingDay = 31),
            testAccount("plain", "Beta"),
        ),
    )

    private fun installmentDates() =
        transactions.stored.sortedBy { it.installmentNumber }.map { it.date }

    @Test
    fun `GIVEN an account that settles installments WHEN the first falls on the statement THEN the choice is on and unpaid`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts(LocalDate(2026, 6, 1)))
            vm.fill("10000", EntryRepeat.Installments)

            assertTrue(vm.uiState.value.offersStatementChoice)
            assertTrue(vm.uiState.value.firstOnStatement)
            vm.save()

            assertEquals(listOf(TEST_TODAY, TEST_TODAY.plus(1, DateTimeUnit.MONTH)), installmentDates())
            assertFalse(transactions.stored.single { it.installmentNumber == 1 }.settled)
            vm.setRepeat(EntryRepeat.Monthly)
            assertFalse(vm.uiState.value.offersStatementChoice)
        }

    @Test
    fun `GIVEN the choice turned off WHEN saved THEN the installments keep their dates on the next statement and undo removes them`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts())
            vm.fill("10000", EntryRepeat.Installments)
            vm.setInstallmentCount("3")
            vm.setFirstOnStatement(false)

            assertFalse(vm.uiState.value.firstOnStatement)
            vm.save()

            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertEquals(
                listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15), LocalDate(2026, 8, 15)),
                stored.map { it.date },
            )
            assertTrue(stored.all { it.onNextStatement && it.autoSettle && !it.settled })
            messenger.shown.single().undo!!.invoke()
            assertTrue(transactions.stored.isEmpty())
            assertTrue(seriesRepository.stored.isEmpty())
        }

    @Test
    fun `GIVEN the choice turned off WHEN the preview is read THEN the last installment date does not change`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts())
            vm.fill("10000", EntryRepeat.Installments)
            vm.setInstallmentCount("3")

            assertEquals(LocalDate(2026, 8, 15), (vm.uiState.value.installmentPlan as FinanceResult.Success).value.lastDate)
            vm.setFirstOnStatement(false)
            assertEquals(LocalDate(2026, 8, 15), (vm.uiState.value.installmentPlan as FinanceResult.Success).value.lastDate)
            vm.setFirstOnStatement(true)
            assertEquals(LocalDate(2026, 8, 15), (vm.uiState.value.installmentPlan as FinanceResult.Success).value.lastDate)
        }

    @Test
    fun `GIVEN a purchase on day thirty one WHEN the choice is off THEN the day returns after short months`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts())
            vm.fill("10000", EntryRepeat.Installments)
            vm.setInstallmentCount("4")
            vm.setDate(LocalDate(2026, 1, 31))
            vm.setFirstOnStatement(false)

            val plan = (vm.uiState.value.installmentPlan as FinanceResult.Success).value
            assertEquals(LocalDate(2026, 4, 30), plan.lastDate)
            vm.save()

            assertEquals(
                listOf(LocalDate(2026, 1, 31), LocalDate(2026, 2, 28), LocalDate(2026, 3, 31), LocalDate(2026, 4, 30)),
                installmentDates(),
            )
            assertTrue(transactions.stored.all { it.onNextStatement })
        }

    @Test
    fun `GIVEN a purchase on day twenty nine WHEN the choice is off THEN february uses its last day`() = runTest {
        val vm = viewModel(accounts = cardAccounts())
        vm.fill("10000", EntryRepeat.Installments)
        vm.setDate(LocalDate(2026, 1, 29))
        vm.setFirstOnStatement(false)

        vm.save()

        assertEquals(listOf(LocalDate(2026, 1, 29), LocalDate(2026, 2, 28)), installmentDates())
    }

    @Test
    fun `GIVEN a future date in december WHEN the choice is off THEN the first installment keeps december and counts in january`() =
        runTest {
            clock.today = LocalDate(2026, 12, 20)
            val vm = viewModel(accounts = cardAccounts())
            vm.fill("10000", EntryRepeat.Installments)
            vm.setDate(LocalDate(2026, 12, 31))

            assertTrue(vm.uiState.value.dateInFuture)
            assertTrue(vm.uiState.value.offersStatementChoice)
            vm.setFirstOnStatement(false)
            vm.save()

            assertEquals(listOf(LocalDate(2026, 12, 31), LocalDate(2027, 1, 31)), installmentDates())
            assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
        }

    @Test
    fun `GIVEN a date in a month before the account settles WHEN picked THEN the choice is not offered`() {
        val vm = viewModel(accounts = cardAccounts(LocalDate(2026, 6, 1)))
        vm.fill("10000", EntryRepeat.Installments)
        vm.setDate(LocalDate(2026, 5, 10))

        assertFalse(vm.uiState.value.offersStatementChoice)
        assertTrue(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN a manual choice WHEN the account or the date change THEN the default comes back`() {
        val vm = viewModel(accounts = cardAccounts())
        vm.fill("10000", EntryRepeat.Installments)

        vm.setFirstOnStatement(false)
        vm.selectAccount("plain")
        assertTrue(vm.uiState.value.firstOnStatement)
        vm.selectAccount("card")
        assertTrue(vm.uiState.value.offersStatementChoice)
        assertTrue(vm.uiState.value.firstOnStatement)

        vm.setFirstOnStatement(false)
        vm.setDate(LocalDate(2026, 6, 10))
        assertTrue(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN a manual choice WHEN the repeat or the type change and come back THEN the choice is kept`() {
        val vm = viewModel(accounts = cardAccounts())
        vm.fill("10000", EntryRepeat.Installments)
        vm.setFirstOnStatement(false)

        vm.setRepeat(EntryRepeat.Monthly)
        vm.setRepeat(EntryRepeat.Installments)
        assertFalse(vm.uiState.value.firstOnStatement)

        vm.setType(TransactionType.INCOME)
        vm.setType(TransactionType.EXPENSE)
        vm.setRepeat(EntryRepeat.Installments)
        assertFalse(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN an account that does not settle WHEN the choice is set THEN it is ignored`() {
        val vm = viewModel(accounts = cardAccounts())
        vm.fill("10000", EntryRepeat.Installments)
        vm.selectAccount("plain")

        vm.setFirstOnStatement(false)

        assertTrue(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN the choice turned off and the first marked paid WHEN saved THEN the first installment is not paid`() =
        runTest {
            val vm = viewModel(accounts = cardAccounts())
            vm.fill("10000", EntryRepeat.Installments)
            vm.setSettled(true)
            vm.setFirstOnStatement(false)

            vm.save()

            assertTrue(transactions.stored.all { !it.settled })
        }

    @Test
    fun `GIVEN out of the calculations WHEN saved THEN the mark is stored and the option opens for a marked entry`() =
        runTest {
            val vm = viewModel()
            vm.type("2500")
            vm.selectCategory("food")
            vm.setExcludedFromTotals(true)
            vm.save()
            assertTrue(transactions.stored.single().excludedFromTotals)

            val marked = viewModel(TransactionEditNavKey(transactionId = transactions.stored.single().id))
            assertTrue(marked.uiState.value.form.excludedFromTotals)
            assertFalse(marked.uiState.value.optionsOpen)
        }

    @Test
    fun `GIVEN an income out of the calculations WHEN saved THEN the mark is stored`() = runTest {
        val vm = viewModel()
        vm.setType(TransactionType.INCOME)
        vm.type("2500")
        vm.selectCategory("pay")
        vm.setExcludedFromTotals(true)

        vm.save()

        val saved = transactions.stored.single()
        assertEquals(TransactionType.INCOME, saved.type)
        assertTrue(saved.excludedFromTotals)
    }

    @Test
    fun `GIVEN an entry out of the calculations WHEN saved as transfer THEN the mark is left out and kept on the form`() =
        runTest {
            val vm = viewModel()
            vm.type("2500")
            vm.setExcludedFromTotals(true)
            vm.setType(TransactionType.TRANSFER)

            assertTrue(vm.uiState.value.form.excludedFromTotals)
            vm.save()

            assertEquals(TransactionType.TRANSFER, transactions.stored.first().type)
            assertTrue(transactions.stored.none { it.excludedFromTotals })
        }

    private suspend fun seedMonthly(firstSettled: Boolean = false) {
        val month = YearMonth(2026, 6)
        val rows = listOf(
            testTransaction("m1", settled = firstSettled, seriesId = "s").copy(occurrenceMonth = month),
            testTransaction("m2", settled = false, seriesId = "s")
                .copy(occurrenceMonth = YearMonth(2026, 7), date = LocalDate(2026, 7, 15)),
        )
        val series = TransactionSeries(
            id = "s", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "food", amountCents = -1_000L,
            description = "mercado", startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
    }

    @Test
    fun `GIVEN a monthly series WHEN editing this and the next THEN every pending one changes and undo restores them`() =
        runTest {
            seedMonthly()
            val before = transactions.getBySeries("s").sortedBy { it.id }
            val viewModel = seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)
            assertEquals(EntryStatus.Ready, viewModel.uiState.value.status)
            assertEquals(false, viewModel.uiState.value.series?.installment)

            viewModel.setDescription("academia")
            viewModel.selectDayOfMonth(20)
            viewModel.save()

            val edited = transactions.getBySeries("s")
            assertTrue(edited.all { it.description == "academia" && it.date.day == 20 })
            assertEquals(TransactionMessage.SeriesSaved, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(before, transactions.getBySeries("s").sortedBy { it.id })
            assertEquals("mercado", seriesRepository.stored.single().description)
        }

    @Test
    fun `GIVEN a paid occurrence WHEN editing this and the next THEN only the pending ones can change value`() =
        runTest {
            seedMonthly(firstSettled = true)

            val viewModel = seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)

            val series = viewModel.uiState.value.series
            assertEquals(true, series?.targetPaid)
            assertEquals(listOf("m2"), series?.reach?.valueChangeable?.map { it.id })
        }

    private fun seriesOf(day: Int = 31, account: String = "a", description: String = "mercado") = TransactionSeries(
        id = "s", kind = SeriesKind.MONTHLY, accountId = account, categoryId = "food", amountCents = -10_000L,
        description = description, startDate = LocalDate(2026, 1, 31), dayOfMonth = day,
        createdAt = TEST_NOW, updatedAt = TEST_NOW,
    )

    private fun occurrence(
        id: String,
        month: YearMonth,
        date: LocalDate,
        settled: Boolean = false,
        account: String = "a",
        description: String = "mercado",
        cents: Long = -10_000L,
    ) = testTransaction(
        id, accountId = account, amountCents = cents, date = date, settled = settled,
        seriesId = "s",
    ).copy(occurrenceMonth = month, description = description)

    @Test
    fun `GIVEN the series moved to another account WHEN an older one changes only the amount THEN account and text stay`() =
        runTest {
            seriesRepository.apply(
                SeriesWrite(
                    series = seriesOf(account = "b", description = "novo"),
                    upserts = listOf(
                        occurrence(
                            "m1", YearMonth(2026, 1), LocalDate(2026, 1, 31), settled = true, description = "velho",
                        ),
                        occurrence(
                            "m2", YearMonth(2026, 7), LocalDate(2026, 7, 31), account = "b", description = "novo",
                        ),
                    ),
                    at = TEST_NOW,
                ),
            )
            val viewModel = seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)

            viewModel.type("20000")
            viewModel.save()

            val next = transactions.get("m2")
            assertEquals("b", next?.accountId)
            assertEquals("novo", next?.description)
            assertEquals(-20_000L, next?.amountCents)
            assertEquals("b", seriesRepository.stored.single().accountId)
            assertEquals("novo", seriesRepository.stored.single().description)
            assertEquals(-20_000L, seriesRepository.stored.single().amountCents)
            assertEquals("velho", transactions.get("m1")?.description)
        }

    @Test
    fun `GIVEN a series on day 31 opened in a short month WHEN editing this and the next THEN the entry values show`() =
        runTest {
            seriesRepository.apply(
                SeriesWrite(
                    series = seriesOf(),
                    upserts = listOf(
                        occurrence("m1", YearMonth(2026, 7), LocalDate(2026, 7, 28), cents = -12_000L),
                    ),
                    at = TEST_NOW,
                ),
            )
            val all =
                seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)
            val one = seriesViewModel("m1", SeriesScope.THIS_ONLY)

            assertEquals(28, all.uiState.value.form.dayOfMonth)
            assertEquals(12_000L, all.uiState.value.form.amount.magnitudeCents)
            assertEquals(28, one.uiState.value.form.dayOfMonth)
            assertEquals(12_000L, one.uiState.value.form.amount.magnitudeCents)
        }

    @Test
    fun `GIVEN a series on day 31 WHEN the person types 28 THEN the series and the pending ones move to 28`() = runTest {
        seriesRepository.apply(
            SeriesWrite(
                series = seriesOf(),
                upserts = listOf(
                    occurrence("m1", YearMonth(2026, 7), LocalDate(2026, 7, 28)),
                    occurrence("m2", YearMonth(2026, 8), LocalDate(2026, 8, 31)),
                ),
                at = TEST_NOW,
            ),
        )
        val viewModel = seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)

        viewModel.selectDayOfMonth(28)
        viewModel.save()

        assertEquals(28, seriesRepository.stored.single().dayOfMonth)
        assertEquals(LocalDate(2026, 8, 28), transactions.get("m2")?.date)
    }

    @Test
    fun `GIVEN a monthly entry that starts months back WHEN reading the state THEN it counts the overdue ones`() =
        runTest {
            val viewModel = viewModel()
            viewModel.type("500")
            viewModel.selectCategory("food")
            viewModel.setRepeat(EntryRepeat.Monthly)

            viewModel.setDate(LocalDate(2026, 3, 10))

            assertEquals(3, viewModel.uiState.value.overdueOnCreation)
            assertFalse(viewModel.uiState.value.monthlyStartTooOld)
        }

    @Test
    fun `GIVEN a monthly entry older than the limit WHEN saving THEN it is blocked and nothing is written`() = runTest {
        val viewModel = viewModel()
        viewModel.type("500")
        viewModel.selectCategory("food")
        viewModel.setRepeat(EntryRepeat.Monthly)
        viewModel.setDate(LocalDate(2020, 1, 10))

        viewModel.save()

        assertTrue(viewModel.uiState.value.monthlyStartTooOld)
        assertEquals(EntryField.Repeat, viewModel.uiState.value.errorFocus?.field)
        assertTrue(seriesRepository.stored.isEmpty())
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN an installment WHEN the account changes to one that settles on the statement THEN the move is counted`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 31)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            val rows = (1..3).map { number ->
                testTransaction("i$number", amountCents = -3_000L, settled = false, seriesId = "i")
                    .copy(
                        occurrenceMonth = null,
                        installmentNumber = number,
                        date = LocalDate(2026, 4 + number, 10),
                    )
            }
            val series = TransactionSeries(
                id = "i", kind = SeriesKind.INSTALLMENT, accountId = "a", categoryId = "food", amountCents = -9_000L,
                installments = 3, startDate = LocalDate(2026, 5, 10), createdAt = TEST_NOW, updatedAt = TEST_NOW,
            )
            seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_AND_NEXT, accounts = withCard)
            assertEquals(0, viewModel.uiState.value.statementMoves)

            viewModel.setPicker(EntryPicker.Account)
            viewModel.selectAccount("card")

            assertEquals(1, viewModel.uiState.value.statementMoves)
            viewModel.setPicker(EntryPicker.Account)
            viewModel.selectAccount("a")
            assertEquals(0, viewModel.uiState.value.statementMoves)
        }

    @Test
    fun `GIVEN a monthly series WHEN editing only this THEN the other and the series stay`() = runTest {
        seedMonthly()
        val viewModel = seriesViewModel("m1", SeriesScope.THIS_ONLY)

        viewModel.setDescription("only")
        viewModel.save()

        assertEquals("only", transactions.get("m1")?.description)
        assertEquals("mercado", transactions.get("m2")?.description)
        assertEquals("mercado", seriesRepository.stored.single().description)
        assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
    }

    private suspend fun seedWithPaid() {
        val rows = listOf(
            occurrence("p1", YearMonth(2026, 5), LocalDate(2026, 5, 15), settled = true),
            occurrence("p2", YearMonth(2026, 6), LocalDate(2026, 6, 15)),
            occurrence("p3", YearMonth(2026, 7), LocalDate(2026, 7, 15)),
        )
        seriesRepository.apply(SeriesWrite(series = seriesOf(day = 15), upserts = rows, at = TEST_NOW))
    }

    private fun key(id: String) = TransactionEditNavKey(transactionId = id, entryId = "new-series")

    private suspend fun seedInstallments(
        account: String = "a",
        firstPaid: Boolean = false,
        currency: String = "BRL",
    ) {
        val rows = (1..3).map { number ->
            testTransaction(
                "i$number", accountId = account, amountCents = -3_000L, seriesId = "i", currency = currency,
                settled = firstPaid && number == 1,
            ).copy(occurrenceMonth = null, installmentNumber = number, date = LocalDate(2026, 4 + number, 10))
        }
        val series = TransactionSeries(
            id = "i", kind = SeriesKind.INSTALLMENT, accountId = account, categoryId = "food", amountCents = -9_000L,
            installments = 3, startDate = LocalDate(2026, 5, 10), currency = currency,
            createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
    }

    @Test
    fun `GIVEN a paid occurrence WHEN editing only it THEN every field can change and undo is exact`() = runTest {
        seedWithPaid()
        val before = transactions.getBySeries("s").sortedBy { it.id }
        val viewModel = seriesViewModel("p1", SeriesScope.THIS_ONLY, entryId = "new-series")
        assertFalse(viewModel.uiState.value.dirty)

        viewModel.typeKey("9")
        viewModel.setExcludedFromTotals(true)
        viewModel.setDate(LocalDate(2026, 5, 10))
        viewModel.setDescription("fixed")
        viewModel.setPicker(EntryPicker.Account)
        assertEquals(EntryPicker.Account, viewModel.uiState.value.picker)
        viewModel.setPicker(null)
        viewModel.save()

        val saved = transactions.get("p1")!!
        assertEquals("fixed", saved.description)
        assertEquals(-9L, saved.amountCents)
        assertTrue(saved.excludedFromTotals)
        assertEquals(LocalDate(2026, 5, 10), saved.date)
        assertTrue(saved.settled)
        assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertEquals(before, transactions.getBySeries("s").sortedBy { it.id })
    }

    @Test
    fun `GIVEN a pending occurrence WHEN marking it as paid in only this THEN it is saved as paid`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p2", SeriesScope.THIS_ONLY, entryId = "new-series")
        assertFalse(viewModel.uiState.value.form.settled)

        viewModel.setSettled(true)
        viewModel.save()

        assertTrue(transactions.get("p2")!!.settled)
    }

    @Test
    fun `GIVEN a paid occurrence WHEN leaving it unpaid in only this THEN it goes back to pending`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p1", SeriesScope.THIS_ONLY, entryId = "new-series")
        assertTrue(viewModel.uiState.value.form.settled)

        viewModel.setSettled(false)
        viewModel.save()

        assertFalse(transactions.get("p1")!!.settled)
    }

    @Test
    fun `GIVEN a paid occurrence WHEN moving it to a future date THEN it stays paid until the person turns it off`() =
        runTest {
            seedWithPaid()
            val viewModel = seriesViewModel("p1", SeriesScope.THIS_ONLY, entryId = "new-series")

            viewModel.setDate(TEST_TODAY.plus(10, DateTimeUnit.DAY))
            assertTrue(viewModel.uiState.value.form.settled)
            assertEquals(OccurrencePayment.PAID, viewModel.uiState.value.payment)
            assertTrue(viewModel.uiState.value.offersSettledChoice)
            viewModel.save()

            assertTrue(transactions.get("p1")!!.settled)
            assertEquals(TEST_TODAY.plus(10, DateTimeUnit.DAY), transactions.get("p1")!!.date)
        }

    @Test
    fun `GIVEN a paid occurrence on a future date WHEN the person turns the switch off THEN it saves as pending`() =
        runTest {
            seedWithPaid()
            val viewModel = seriesViewModel("p1", SeriesScope.THIS_ONLY, entryId = "new-series")
            viewModel.setDate(TEST_TODAY.plus(10, DateTimeUnit.DAY))

            viewModel.setSettled(false)
            viewModel.save()

            assertFalse(transactions.get("p1")!!.settled)
        }

    @Test
    fun `GIVEN an installment on the statement WHEN the account has no statement THEN the form shows paid by hand and saves it`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            seedInstallments(account = "card")
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")
            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)

            viewModel.selectAccount("a")

            assertEquals(OccurrencePayment.PAID, viewModel.uiState.value.payment)
            assertTrue(viewModel.uiState.value.form.settled)
            viewModel.save()
            assertTrue(transactions.get("i2")!!.settled)
        }

    @Test
    fun `GIVEN a pending installment moved to a statement WHEN the person turns paid off THEN it stays pending`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            seedInstallments(account = "card")
            transactions.upsert(transactions.get("i3")!!.copy(date = LocalDate(2026, 8, 10)))
            val viewModel = seriesViewModel("i3", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")

            viewModel.setDate(LocalDate(2026, 6, 20))
            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
            viewModel.setSettled(false)

            assertEquals(OccurrencePayment.PENDING, viewModel.uiState.value.payment)
            assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)
            viewModel.save()
            assertFalse(transactions.get("i3")!!.autoSettle)
        }

    @Test
    fun `GIVEN installments with an amount of their own WHEN editing this and the next untouched THEN nothing changes`() =
        runTest {
            seedInstallments()
            transactions.upsert(transactions.get("i3")!!.copy(amountCents = -5_000L))
            val before = transactions.getBySeries("i").sortedBy { it.id }
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_AND_NEXT, entryId = "new-series")

            val totals = viewModel.uiState.value.purchaseTotals
            assertEquals(totals?.currentCents, totals?.newCents)
            assertFalse(viewModel.uiState.value.dirty)
            viewModel.save()

            assertEquals(before, transactions.getBySeries("i").sortedBy { it.id })
            assertTrue(messenger.shown.isEmpty())
        }

    @Test
    fun `GIVEN installments with an amount of their own WHEN typing the opening value THEN it is written to the next ones`() =
        runTest {
            seedInstallments()
            transactions.upsert(transactions.get("i3")!!.copy(amountCents = -5_000L))
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_AND_NEXT, entryId = "new-series")

            viewModel.type("3000")
            assertTrue(viewModel.uiState.value.dirty)
            viewModel.save()

            assertEquals(-3_000L, transactions.get("i3")!!.amountCents)
            assertEquals(TransactionMessage.SeriesSaved, messenger.shown.single().message)
        }

    @Test
    fun `GIVEN this and the next WHEN opened THEN there is no paid switch and the date is the day`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p2", SeriesScope.THIS_AND_NEXT, entryId = "new-series")

        val state = viewModel.uiState.value
        assertFalse(state.offersSettledChoice)
        assertFalse(state.series?.thisOnly == true)
        assertFalse(state.dirty)
        viewModel.selectDayOfMonth(20)
        viewModel.save()
        assertEquals(20, seriesRepository.stored.single().dayOfMonth)
    }

    @Test
    fun `GIVEN the day sheet WHEN a day is chosen THEN it closes and applies to the next ones`() = runTest {
        seedMonthly()
        val viewModel =
            seriesViewModel("m1", SeriesScope.THIS_AND_NEXT)
        assertTrue(viewModel.uiState.value.offersDayOfMonth)
        viewModel.setPicker(EntryPicker.Day)

        viewModel.selectDayOfMonth(25)

        assertNull(viewModel.uiState.value.picker)
        assertEquals(25, viewModel.uiState.value.form.dayOfMonth)
        viewModel.save()
        assertEquals(25, seriesRepository.stored.single().dayOfMonth)
        assertEquals(25, transactions.get("m2")?.date?.day)
    }

    @Test
    fun `GIVEN only this one WHEN opened THEN there is no day choice`() = runTest {
        seedMonthly()
        val viewModel = seriesViewModel("m1", SeriesScope.THIS_ONLY)
        val day = viewModel.uiState.value.form.dayOfMonth

        viewModel.selectDayOfMonth(25)

        assertFalse(viewModel.uiState.value.offersDayOfMonth)
        assertEquals(day, viewModel.uiState.value.form.dayOfMonth)
    }

    @Test
    fun `GIVEN a series WHEN the type is changed THEN it stays as it is`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p2", SeriesScope.THIS_ONLY, entryId = "new-series")

        viewModel.setType(TransactionType.INCOME)

        assertEquals(TransactionType.EXPENSE, viewModel.uiState.value.form.type)
    }

    @Test
    fun `GIVEN a series edit WHEN saving twice THEN it is written once`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p2", SeriesScope.THIS_ONLY, entryId = "new-series")
        viewModel.setDescription("fixed")

        viewModel.save()
        viewModel.save()

        assertEquals(1, messenger.shown.size)
    }

    @Test
    fun `GIVEN an installment WHEN changing the value of only this THEN the total follows and undo is exact`() =
        runTest {
            seedInstallments()
            val before = transactions.getBySeries("i").sortedBy { it.id }
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, entryId = "new-series")
            val info = viewModel.uiState.value.series
            assertEquals(2, info?.position)
            assertEquals(3, info?.count)
            assertEquals(listOf(2), info?.reach?.reached?.map { it.installmentNumber })

            "4000".forEach { viewModel.typeKey("$it") }

            assertEquals(-9_000L, viewModel.uiState.value.purchaseTotals?.currentCents)
            assertEquals(-10_000L, viewModel.uiState.value.purchaseTotals?.newCents)
            viewModel.save()
            assertEquals(-4_000L, transactions.get("i2")!!.amountCents)
            assertEquals(-3_000L, transactions.get("i1")!!.amountCents)
            assertEquals(-10_000L, seriesRepository.stored.single().amountCents)
            assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(before, transactions.getBySeries("i").sortedBy { it.id })
            assertEquals(-9_000L, seriesRepository.stored.single().amountCents)
        }

    @Test
    fun `GIVEN an installment WHEN changing the value of this and the next THEN every pending one changes`() =
        runTest {
            seedInstallments(firstPaid = true)
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_AND_NEXT, entryId = "new-series")
            assertEquals(listOf(2, 3), viewModel.uiState.value.series?.reach?.reached?.map { it.installmentNumber })

            "4000".forEach { viewModel.typeKey("$it") }

            assertEquals(-11_000L, viewModel.uiState.value.purchaseTotals?.newCents)
            viewModel.save()
            assertEquals(-3_000L, transactions.get("i1")!!.amountCents)
            assertEquals(-4_000L, transactions.get("i2")!!.amountCents)
            assertEquals(-4_000L, transactions.get("i3")!!.amountCents)
            assertEquals(TransactionMessage.SeriesSaved, messenger.shown.single().message)
        }

    @Test
    fun `GIVEN an installment in another currency WHEN opened THEN the values use that currency`() = runTest {
        val usd = FakeFinancialAccountRepository(listOf(testAccount("usd", currency = "USD"), testAccount("a")))
        seedInstallments(account = "usd", currency = "USD")
        val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = usd, entryId = "new-series")

        assertEquals("USD", viewModel.uiState.value.currency)
        assertEquals(-9_000L, viewModel.uiState.value.purchaseTotals?.currentCents)
    }

    @Test
    fun `GIVEN every installment paid WHEN editing this and the next THEN the description reaches the paid ones`() =
        runTest {
            seedInstallments()
            listOf("i1", "i2", "i3").forEach { id ->
                transactions.upsert(transactions.get(id)!!.copy(settled = true))
            }
            val viewModel = seriesViewModel("i1", SeriesScope.THIS_AND_NEXT, entryId = "new-series")
            viewModel.setDescription("fixed")

            viewModel.save()

            assertNull(viewModel.uiState.value.saveIssue)
            assertEquals(TransactionMessage.SeriesSaved, messenger.shown.single().message)
            val rows = transactions.getBySeries("i")
            assertEquals(listOf("fixed", "fixed", "fixed"), rows.map { it.description })
            assertTrue(rows.all { it.settled && it.amountCents == -3_000L && it.accountId == "a" })
        }

    @Test
    fun `GIVEN every installment paid meanwhile WHEN saving only a new value THEN it reports nothing pending`() =
        runTest {
            seedInstallments()
            val viewModel = seriesViewModel("i1", SeriesScope.THIS_AND_NEXT)
            listOf("i1", "i2", "i3").forEach { id ->
                transactions.upsert(transactions.get(id)!!.copy(settled = true))
            }
            viewModel.type("4000")

            viewModel.save()

            assertEquals(SaveIssue.NothingPending, viewModel.uiState.value.saveIssue)
            assertTrue(messenger.shown.isEmpty())
        }

    @Test
    fun `GIVEN a pending installment WHEN the new date lands on a closed statement THEN the form warns it counts as paid`() = runTest {
        val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
        val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
        seedInstallments(account = "card")
        transactions.upsert(transactions.get("i3")!!.copy(date = LocalDate(2026, 8, 10)))
        val viewModel = seriesViewModel("i3", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")
        assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)

        viewModel.setDate(LocalDate(2026, 6, 20))

        assertEquals(1, viewModel.uiState.value.statementPaidAfterAwaiting)
        assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)
    }

    @Test
    fun `GIVEN an installment on the statement WHEN opened THEN it is paid and can leave the statement`() = runTest {
        val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
        val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
        seedInstallments(account = "card")
        val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")
        assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
        assertTrue(viewModel.uiState.value.form.settled)
        assertFalse(viewModel.uiState.value.dirty)

        viewModel.setSettled(false)
        viewModel.save()

        assertFalse(transactions.get("i2")!!.autoSettle)
        assertFalse(transactions.get("i2")!!.settled)
    }

    @Test
    fun `GIVEN an installment on the statement WHEN the date goes to a future month THEN the form shows pending and saves it so`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            seedInstallments(account = "card")
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")
            assertTrue(viewModel.uiState.value.offersSettledChoice)

            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)

            viewModel.setDate(LocalDate(2026, 7, 10))

            assertFalse(viewModel.uiState.value.form.settled)
            assertTrue(viewModel.uiState.value.offersSettledChoice)
            viewModel.save()
            assertEquals(LocalDate(2026, 7, 10), transactions.get("i2")!!.date)
            assertFalse(transactions.get("i2")!!.settled)
            assertTrue(transactions.get("i2")!!.autoSettle)
        }

    @Test
    fun `GIVEN an installment on the statement moved to a future month WHEN paid ahead THEN it is paid on its new date`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            seedInstallments(account = "card")
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")

            viewModel.setDate(LocalDate(2026, 7, 10))
            viewModel.setSettled(true)
            assertTrue(viewModel.uiState.value.form.settled)
            viewModel.save()

            assertEquals(LocalDate(2026, 7, 10), transactions.get("i2")!!.date)
            assertTrue(transactions.get("i2")!!.settled)
        }

    @Test
    fun `GIVEN a saved entry WHEN repeating it in installments THEN it becomes the first one and undo gives it back`() =
        runTest {
            transactions.upsert(testTransaction("t1", amountCents = -9_000L))
            val before = transactions.get("t1")
            val viewModel = viewModel(key("t1"))
            assertTrue(viewModel.uiState.value.canRepeat)
            assertFalse(viewModel.uiState.value.dirty)

            viewModel.setRepeat(EntryRepeat.Installments)
            viewModel.setInstallmentCount("3")
            viewModel.save()

            assertEquals(SeriesKind.INSTALLMENT, seriesRepository.stored.single().kind)
            assertEquals(1, transactions.get("t1")!!.installmentNumber)
            assertEquals(3, transactions.getBySeries(seriesRepository.stored.single().id).size)
            assertEquals(TransactionMessage.InstallmentsSaved, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(before, transactions.get("t1"))
            assertTrue(seriesRepository.stored.isEmpty())
        }

    @Test
    fun `GIVEN a saved entry WHEN repeating it every month THEN it becomes the first month`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val viewModel = viewModel(key("t1"))

        viewModel.setRepeat(EntryRepeat.Monthly)
        viewModel.save()

        assertEquals(SeriesKind.MONTHLY, seriesRepository.stored.single().kind)
        assertEquals(seriesRepository.stored.single().id, transactions.get("t1")!!.seriesId)
        assertEquals(TransactionMessage.MonthlySaved, messenger.shown.single().message)
    }

    @Test
    fun `GIVEN a saved transfer WHEN opened THEN it cannot repeat`() = runTest {
        transactions.upsert(
            testTransaction("t1", type = TransactionType.TRANSFER, counterAccountId = "b", categoryId = null),
        )

        assertFalse(viewModel(key("t1")).uiState.value.canRepeat)
    }

    @Test
    fun `GIVEN a saved entry WHEN changing its type THEN the type changes and the form is not dirty at first`() =
        runTest {
            transactions.upsert(testTransaction("t1"))
            val viewModel = viewModel(key("t1"))
            assertFalse(viewModel.uiState.value.dirty)

            viewModel.setType(TransactionType.INCOME)

            assertEquals(TransactionType.INCOME, viewModel.uiState.value.form.type)
        }

    @Test
    fun `GIVEN an installment on a future statement date WHEN paid is turned off and on THEN it is offered and clean again`() =
        runTest {
            val card = testAccount("card", "Cartao").copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
            val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
            seedInstallments(account = "card")
            transactions.upsert(transactions.get("i2")!!.copy(date = LocalDate(2026, 6, 25)))
            val viewModel = seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = withCard, entryId = "new-series")
            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)

            viewModel.setSettled(false)
            assertEquals(OccurrencePayment.PENDING, viewModel.uiState.value.payment)
            assertTrue(viewModel.uiState.value.offersSettledChoice)
            viewModel.setSettled(true)

            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
            assertFalse(viewModel.uiState.value.dirty)
        }

    @Test
    fun `GIVEN a simple entry WHEN saving without a change THEN nothing is written and no toast is shown`() =
        runTest {
            transactions.upsert(testTransaction("t1", amountCents = -1_000L))
            val before = transactions.get("t1")
            val viewModel = viewModel(TransactionEditNavKey(transactionId = "t1"))

            viewModel.save()

            assertEquals(before, transactions.get("t1"))
            assertTrue(messenger.shown.isEmpty())
            assertTrue(viewModel.uiState.value.formStatus.saved)
        }

    @Test
    fun `GIVEN a positive adjustment WHEN the sign is toggled THEN the signed value is shown and saved and the form is dirty`() =
        runTest {
            seedAdjustment()
            val viewModel = viewModel(key("adj"))
            assertTrue(viewModel.uiState.value.showsSignedAmount)
            assertFalse(viewModel.uiState.value.dirty)

            viewModel.flipSign()

            assertEquals(-5_000L, viewModel.uiState.value.form.amount.cents)
            assertTrue(viewModel.uiState.value.dirty)
            viewModel.save()
            assertEquals(-5_000L, transactions.get("adj")!!.amountCents)
        }

    @Test
    fun `GIVEN an adjustment WHEN saving without a change THEN nothing is written and no toast is shown`() = runTest {
        seedAdjustment()
        val before = transactions.get("adj")
        val viewModel = viewModel(key("adj"))

        viewModel.save()

        assertEquals(before, transactions.get("adj"))
        assertTrue(messenger.shown.isEmpty())
        assertTrue(viewModel.uiState.value.formStatus.saved)
    }

    @Test
    fun `GIVEN a new entry WHEN installments are set and repeat goes back to none THEN the form is not dirty`() {
        val viewModel = viewModel()
        viewModel.setRepeat(EntryRepeat.Installments)
        viewModel.setInstallmentCount("5")
        viewModel.setInstallmentMode(InstallmentAmountMode.PerInstallment)

        viewModel.setRepeat(EntryRepeat.None)

        assertFalse(viewModel.uiState.value.dirty)
    }

    @Test
    fun `GIVEN an expense WHEN asking for the options THEN they open and close`() {
        val vm = viewModel()

        vm.setOptionsVisible(true)
        assertTrue(vm.uiState.value.optionsOpen)
        vm.setOptionsVisible(false)

        assertFalse(vm.uiState.value.optionsOpen)
    }

    @Test
    fun `GIVEN a transfer or an adjustment WHEN asking for the options THEN they stay closed`() = runTest {
        seedAdjustment()
        listOf(
            viewModel(TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER)),
            viewModel(key("adj")),
        ).forEach { vm ->
            assertEquals(EntryStatus.Ready, vm.uiState.value.status)

            vm.setOptionsVisible(true)

            assertFalse(vm.uiState.value.canRepeat)
            assertFalse(vm.uiState.value.optionsOpen)
        }
    }

    @Test
    fun `GIVEN a new future entry WHEN single or monthly THEN the paid choice goes away and today it is there`() {
        listOf(EntryRepeat.None, EntryRepeat.Monthly).forEach { repeat ->
            val vm = viewModel()
            vm.setRepeat(repeat)
            assertTrue(vm.uiState.value.offersSettledChoice)

            vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))

            assertFalse(vm.uiState.value.offersSettledChoice)
        }
    }

    @Test
    fun `GIVEN future installments WHEN paid ahead THEN the paid choice stays`() {
        val vm = viewModel()
        vm.fill("10000", EntryRepeat.Installments)
        vm.setDate(TEST_TODAY.plus(3, DateTimeUnit.DAY))
        assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
        assertTrue(vm.uiState.value.offersSettledChoice)

        vm.setSettled(true)

        assertTrue(vm.uiState.value.form.settled)
        assertTrue(vm.uiState.value.offersSettledChoice)
    }

    @Test
    fun `GIVEN only this occurrence WHEN it is in the future THEN only a paid one offers the paid choice`() = runTest {
        seedWithPaid()
        val pending = seriesViewModel("p2", SeriesScope.THIS_ONLY, entryId = "new-series")
        pending.setDate(TEST_TODAY.plus(10, DateTimeUnit.DAY))
        assertFalse(pending.uiState.value.offersSettledChoice)

        val paid = seriesViewModel("p1", SeriesScope.THIS_ONLY, entryId = "new-series")
        paid.setDate(TEST_TODAY.plus(10, DateTimeUnit.DAY))
        assertTrue(paid.uiState.value.offersSettledChoice)
    }

    @Test
    fun `GIVEN this and the next WHEN the occurrence is in the future THEN no paid choice is offered`() = runTest {
        seedWithPaid()

        val vm = seriesViewModel("p3", SeriesScope.THIS_AND_NEXT, entryId = "new-series")

        assertTrue(vm.uiState.value.dateInFuture)
        assertFalse(vm.uiState.value.offersSettledChoice)
    }

    @Test
    fun `GIVEN only a choice from the options WHEN closing THEN it asks before discarding`() {
        listOf<TransactionEditViewModel.() -> Unit>(
            { setExcludedFromTotals(true) },
            { setRepeat(EntryRepeat.Monthly) },
        ).forEach { choose ->
            val vm = viewModel()
            vm.setOptionsVisible(true)
            vm.choose()
            vm.setOptionsVisible(false)

            vm.requestClose()

            assertTrue(vm.uiState.value.dirty)
            assertTrue(vm.uiState.value.formStatus.discardConfirmVisible)
            assertFalse(vm.uiState.value.formStatus.closed)
        }
    }

    private suspend fun seedAdjustment() {
        transactions.upsert(
            testTransaction("adj", categoryId = null, amountCents = 5_000L, type = TransactionType.ADJUSTMENT),
        )
    }

    @Test
    fun `GIVEN a balance adjustment WHEN editing THEN value date and description change and undo is exact`() =
        runTest {
            seedAdjustment()
            val before = transactions.get("adj")
            val viewModel = viewModel(key("adj"))
            val state = viewModel.uiState.value
            assertEquals(EntryStatus.Ready, state.status)
            assertTrue(state.isAdjustment)
            assertFalse(state.canRepeat)
            assertFalse(state.dirty)
            assertEquals(5_000L, state.form.amount.cents)

            viewModel.typeKey("7")
            viewModel.typeKey("0")
            viewModel.typeKey("0")
            viewModel.flipSign()
            viewModel.setDate(TEST_TODAY.minus(2, DateTimeUnit.DAY))
            viewModel.setDescription("ajuste")
            viewModel.save()

            val saved = transactions.get("adj")!!
            assertEquals(-700L, saved.amountCents)
            assertEquals(TEST_TODAY.minus(2, DateTimeUnit.DAY), saved.date)
            assertEquals("ajuste", saved.description)
            assertEquals("a", saved.accountId)
            assertEquals(TransactionMessage.Saved, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(before, transactions.get("adj"))
        }

    @Test
    fun `GIVEN a balance adjustment WHEN the type or a future date is tried THEN they are ignored`() = runTest {
        seedAdjustment()
        val viewModel = viewModel(key("adj"))

        viewModel.setType(TransactionType.INCOME)
        viewModel.setDate(TEST_TODAY.plus(1, DateTimeUnit.DAY))

        assertEquals(TransactionType.ADJUSTMENT, viewModel.uiState.value.form.type)
        assertEquals(TEST_TODAY, viewModel.uiState.value.form.date)
    }

    @Test
    fun `GIVEN a balance adjustment WHEN the clock goes back before saving THEN the future date is reported`() =
        runTest {
            seedAdjustment()
            val viewModel = viewModel(key("adj"))
            viewModel.setDescription("ajuste")

            clock.today = TEST_TODAY.minus(1, DateTimeUnit.DAY)
            viewModel.save()

            assertEquals(SaveIssue.FutureSettlement, viewModel.uiState.value.saveIssue)
            assertTrue(messenger.shown.isEmpty())
        }

    @Test
    fun `GIVEN a mixed change from a paid occurrence WHEN saving THEN each field reaches its range and undo is exact`() =
        runTest {
            seedWithPaid()
            val before = transactions.getBySeries("s").sortedBy { it.id }
            val viewModel = seriesViewModel("p1", SeriesScope.THIS_AND_NEXT)

            viewModel.setDescription("fixed")
            viewModel.typeKey("5")
            viewModel.save()

            val paid = transactions.get("p1")!!
            assertEquals("fixed", paid.description)
            assertEquals(before.first().amountCents, paid.amountCents)
            assertTrue(paid.settled)
            assertEquals("fixed", transactions.get("p3")?.description)
            assertEquals(5L, kotlin.math.abs(transactions.get("p3")!!.amountCents))
            assertEquals(TransactionMessage.SeriesSaved, messenger.shown.single().message)
            messenger.shown.single().undo?.invoke()
            assertEquals(before, transactions.getBySeries("s").sortedBy { it.id })
            assertEquals("mercado", seriesRepository.stored.single().description)
        }

    @Test
    fun `GIVEN an amount change only from a paid occurrence WHEN saving THEN the paid one stays as it was`() = runTest {
        seedWithPaid()
        val before = transactions.get("p1")
        val viewModel = seriesViewModel("p1", SeriesScope.THIS_AND_NEXT)

        viewModel.typeKey("5")
        viewModel.save()

        assertEquals(before, transactions.get("p1"))
        assertEquals(5L, kotlin.math.abs(transactions.get("p2")!!.amountCents))
    }

    @Test
    fun `GIVEN an installment WHEN editing THEN the amount can change`() = runTest {
        val installment = testTransaction("i1", amountCents = -3_000L, settled = false, seriesId = "i")
            .copy(occurrenceMonth = null, installmentNumber = 1)
        val series = TransactionSeries(
            id = "i", kind = SeriesKind.INSTALLMENT, accountId = "a", categoryId = "food", amountCents = -9_000L,
            installments = 3, startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = listOf(installment), at = TEST_NOW))
        val viewModel = seriesViewModel("i1", SeriesScope.THIS_ONLY)

        viewModel.typeKey("5")

        assertEquals(true, viewModel.uiState.value.series?.installment)
        assertEquals(5L, viewModel.uiState.value.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a series entry WHEN duplicating THEN it opens as a new simple entry without repeat`() = runTest {
        seedMonthly()

        val viewModel = viewModel(TransactionEditNavKey(duplicateOfId = "m1"))

        assertEquals(EntryStatus.Ready, viewModel.uiState.value.status)
        assertTrue(viewModel.uiState.value.isNew)
        assertNull(viewModel.uiState.value.series)
        assertEquals(EntryRepeat.None, viewModel.uiState.value.form.repeat)
    }

    @Test
    fun `GIVEN more categories than tiles WHEN one outside is chosen THEN it leads and tapping a tile keeps the order`() {
        val many = FakeCategoryRepository((1..12).map { testCategory("c" + it.toString().padStart(2, '0')) })
        val vm = viewModel(categories = many)
        val initial = vm.uiState.value.categoryTiles.map { it.id }
        assertEquals(8, initial.size)
        assertFalse("c12" in initial)

        vm.selectCategory("c12")
        val led = vm.uiState.value.categoryTiles.map { it.id }
        assertEquals(8, led.size)
        assertEquals("c12", led.first())

        vm.selectCategory("c02", fromTile = true)
        assertEquals(led, vm.uiState.value.categoryTiles.map { it.id })
        assertEquals("c02", vm.uiState.value.form.categoryId)
    }

    @Test
    fun `GIVEN a category from the 5th to the 8th position WHEN chosen outside the tiles THEN it leads and the strip restarts`() {
        val many = FakeCategoryRepository((1..12).map { testCategory("c" + it.toString().padStart(2, '0')) })
        val vm = viewModel(categories = many)

        (5..8).forEach { position ->
            val id = "c" + position.toString().padStart(2, '0')
            val before = vm.uiState.value.categoryStripVersion

            vm.selectCategory(id)

            assertEquals(id, vm.uiState.value.categoryTiles.first().id)
            assertTrue(vm.uiState.value.categoryStripVersion > before)
        }
    }

    @Test
    fun `GIVEN a category among the first four WHEN chosen outside the tiles THEN the order stays the plain one`() {
        val many = FakeCategoryRepository((1..12).map { testCategory("c" + it.toString().padStart(2, '0')) })
        val vm = viewModel(categories = many)
        vm.selectCategory("c12")

        vm.selectCategory("c03")

        assertEquals((1..8).map { "c" + it.toString().padStart(2, '0') }, vm.uiState.value.categoryTiles.map { it.id })
    }

    @Test
    fun `GIVEN the 6th category WHEN tapped on its tile THEN the order and the strip stay`() {
        val many = FakeCategoryRepository((1..12).map { testCategory("c" + it.toString().padStart(2, '0')) })
        val vm = viewModel(categories = many)
        val order = vm.uiState.value.categoryTiles.map { it.id }
        val version = vm.uiState.value.categoryStripVersion

        vm.selectCategory("c06", fromTile = true)

        assertEquals(order, vm.uiState.value.categoryTiles.map { it.id })
        assertEquals(version, vm.uiState.value.categoryStripVersion)
    }

    @Test
    fun `GIVEN no entries WHEN opened THEN the categories are alphabetical with the protected one last`() {
        val vm = viewModel(categories = categoriesToRank())

        assertEquals(listOf("a", "b", "c", "other"), vm.expenseCategoryIds())
    }

    @Test
    fun `GIVEN used categories WHEN opened THEN the most used comes first and ties are alphabetical`() = runTest {
        transactions.upsert(testTransaction("1", categoryId = "c"))
        transactions.upsert(testTransaction("2", categoryId = "c"))
        transactions.upsert(testTransaction("3", categoryId = "b"))
        transactions.upsert(testTransaction("4", categoryId = "a"))
        transactions.upsert(testTransaction("5", categoryId = "other"))
        transactions.upsert(testTransaction("6", categoryId = "other"))
        transactions.upsert(testTransaction("7", categoryId = "other"))

        val vm = viewModel(categories = categoriesToRank())

        assertEquals(listOf("c", "a", "b", "other"), vm.expenseCategoryIds())
        assertEquals("c", vm.uiState.value.categoryTiles.first().id)
    }

    @Test
    fun `GIVEN a series and a deleted entry WHEN opened THEN the series counts once and the deleted does not`() =
        runTest {
            repeat(3) { transactions.upsert(testTransaction("s$it", categoryId = "a", seriesId = "phone")) }
            transactions.upsert(testTransaction("1", categoryId = "b"))
            transactions.upsert(testTransaction("2", categoryId = "b"))
            transactions.upsert(testTransaction("3", categoryId = "c"))
            transactions.upsert(testTransaction("4", categoryId = "c"))
            transactions.delete("4", TEST_NOW)

            val vm = viewModel(categories = categoriesToRank())

            assertEquals(listOf("b", "a", "c", "other"), vm.expenseCategoryIds())
        }

    @Test
    fun `GIVEN an open entry WHEN another entry is saved THEN the category order stays`() = runTest {
        val vm = viewModel(categories = categoriesToRank())

        transactions.upsert(testTransaction("1", categoryId = "c"))

        assertEquals(listOf("a", "b", "c", "other"), vm.expenseCategoryIds())
    }

    private fun categoriesToRank() = FakeCategoryRepository(
        listOf(
            testCategory("c"),
            testCategory("other", systemKey = "other_expense"),
            testCategory("b"),
            testCategory("a"),
        ),
    )

    private fun TransactionEditViewModel.expenseCategoryIds() = uiState.value.categoriesOfFlow.map { it.id }

    @Test
    fun `GIVEN a category error WHEN a category is chosen THEN the error clears`() {
        val vm = viewModel()
        vm.type("500")
        vm.save()
        assertTrue(vm.uiState.value.categoryError)

        vm.selectCategory("food")

        assertFalse(vm.uiState.value.categoryError)
    }

    @Test
    fun `GIVEN a sheet open WHEN the calendar opens THEN the sheet closes`() {
        val vm = viewModel()
        vm.setPicker(EntryPicker.Account)

        vm.setDatePickerVisible(true)

        assertNull(vm.uiState.value.picker)
        assertTrue(vm.uiState.value.datePickerVisible)
    }

    @Test
    fun `GIVEN a transfer between two accounts WHEN the amount is typed THEN each side shows the balance before and after`() {
        val rich = FakeFinancialAccountRepository(
            listOf(testAccount("a", "Alfa").copy(openingBalanceCents = 100_000L), testAccount("b", "Beta")),
        )
        val vm = viewModel(accounts = rich)
        vm.setType(TransactionType.TRANSFER)
        vm.type("30000")

        val view = requireNotNull(vm.uiState.value.transferView)

        assertEquals(100_000L, view.from.balanceCents)
        assertEquals(70_000L, view.from.balanceAfterCents)
        assertEquals(0L, view.to.balanceCents)
        assertEquals(30_000L, view.to.balanceAfterCents)
        assertFalse(view.pendingNote)
    }

    @Test
    fun `GIVEN a transfer set as not paid WHEN previewing THEN the balances stay and the note is on`() {
        val rich = FakeFinancialAccountRepository(
            listOf(testAccount("a", "Alfa").copy(openingBalanceCents = 100_000L), testAccount("b", "Beta")),
        )
        val vm = viewModel(accounts = rich)
        vm.setType(TransactionType.TRANSFER)
        vm.type("30000")
        vm.setSettled(false)

        val view = requireNotNull(vm.uiState.value.transferView)

        assertEquals(100_000L, view.from.balanceAfterCents)
        assertTrue(view.pendingNote)
    }

    @Test
    fun `GIVEN a transfer WHEN the accounts are not chosen yet THEN there are no balances and the form is still usable`() {
        val three = FakeFinancialAccountRepository(
            listOf(testAccount("a", "Alfa"), testAccount("b", "Beta"), testAccount("c", "Gama")),
        )
        val vm = viewModel(accounts = three)
        vm.setType(TransactionType.TRANSFER)

        val view = requireNotNull(vm.uiState.value.transferView)

        assertNull(view.to.account)
        assertNull(view.to.balanceCents)
    }

    @Test
    fun `GIVEN an entry that is not a transfer WHEN reading the transfer view THEN there is none`() {
        assertNull(viewModel().uiState.value.transferView)
    }

    @Test
    fun `GIVEN the calendar open WHEN a date is chosen THEN the calendar closes`() {
        val vm = viewModel()
        vm.setDatePickerVisible(true)
        assertTrue(vm.uiState.value.datePickerVisible)

        vm.setDate(TEST_TODAY)

        assertNull(vm.uiState.value.picker)
        assertFalse(vm.uiState.value.datePickerVisible)
    }

    @Test
    fun `GIVEN an account with a bank WHEN the catalog is available THEN the logo is offered and the form never waits for it`() {
        val bank = testAccount("n", "Nubank").copy(institutionIspb = "123")
        val withBank = FakeFinancialAccountRepository(listOf(bank))
        val institutions = FakeInstitutionRepository()
        val vm = viewModel(accounts = withBank, institutions = institutions)
        val option = vm.uiState.value.account("n")

        assertEquals(EntryStatus.Ready, vm.uiState.value.status)
        assertNull(vm.uiState.value.logoUrl(option))

        institutions.catalog.value = InstitutionCatalog.Available(
            listOf(
                Institution(
                    ispb = "123",
                    code = 260,
                    name = "Nu",
                    fullName = "Nu Pagamentos",
                    logoUrl = "https://logo/nu.png",
                ),
            ),
        )

        assertEquals("https://logo/nu.png", vm.uiState.value.logoUrl(vm.uiState.value.account("n")))
    }

    private fun closingAccounts(closingDay: Int) = FakeFinancialAccountRepository(
        listOf(
            testAccount("card", "Alfa").copy(
                settleInstallmentsFrom = LocalDate(2026, 1, 1),
                statementClosingDay = closingDay,
            ),
            testAccount("plain", "Beta"),
        ),
    )

    private fun closingViewModel(closingDay: Int, purchase: LocalDate): TransactionEditViewModel {
        val vm = viewModel(accounts = closingAccounts(closingDay))
        vm.fill("10000", EntryRepeat.Installments)
        vm.setDate(purchase)
        return vm
    }

    @Test
    fun `GIVEN a purchase the day before the closing WHEN opened THEN the first installment is on this statement`() =
        runTest {
            val vm = closingViewModel(15, LocalDate(2026, 6, 14))

            assertTrue(vm.uiState.value.offersStatementChoice)
            assertTrue(vm.uiState.value.firstOnStatement)
            vm.save()

            assertEquals(listOf(LocalDate(2026, 6, 14), LocalDate(2026, 7, 14)), installmentDates())
            assertTrue(transactions.stored.all { !it.settled })
        }

    @Test
    fun `GIVEN a purchase on the closing day WHEN opened THEN the first installment goes to the next statement`() =
        runTest {
            val vm = closingViewModel(15, LocalDate(2026, 6, 15))

            assertFalse(vm.uiState.value.firstOnStatement)
            vm.save()

            assertEquals(listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15)), installmentDates())
            assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
        }

    @Test
    fun `GIVEN a purchase the day after the closing WHEN opened THEN the first installment goes to the next statement`() {
        val vm = closingViewModel(15, LocalDate(2026, 6, 16))

        assertFalse(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN a closing day beyond a short month WHEN the purchase is on its last day THEN it goes to the next statement`() =
        runTest {
            val vm = closingViewModel(31, LocalDate(2026, 2, 27))
            assertTrue(vm.uiState.value.firstOnStatement)

            vm.setDate(LocalDate(2026, 2, 28))
            assertFalse(vm.uiState.value.firstOnStatement)
            vm.save()

            assertEquals(listOf(LocalDate(2026, 2, 28), LocalDate(2026, 3, 28)), installmentDates())
            assertTrue(transactions.stored.all { it.onNextStatement })
        }

    @Test
    fun `GIVEN an account without a statement WHEN installments are chosen THEN the paid first installment stays`() {
        val vm = closingViewModel(15, LocalDate(2026, 6, 10))
        vm.selectAccount("plain")

        assertFalse(vm.uiState.value.offersStatementChoice)
        assertTrue(vm.uiState.value.offersSettledChoice)
        assertTrue(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN a purchase in a future month WHEN opened THEN the choice follows the closing day and saves consistently`() =
        runTest {
            val vm = closingViewModel(15, LocalDate(2026, 8, 10))
            assertTrue(vm.uiState.value.offersStatementChoice)
            assertTrue(vm.uiState.value.firstOnStatement)

            vm.setDate(LocalDate(2026, 8, 20))
            assertTrue(vm.uiState.value.offersStatementChoice)
            assertFalse(vm.uiState.value.firstOnStatement)
            val plan = (vm.uiState.value.installmentPlan as FinanceResult.Success).value
            vm.save()

            assertEquals(listOf(LocalDate(2026, 8, 20), LocalDate(2026, 9, 20)), installmentDates())
            assertEquals(plan.lastDate, installmentDates().last())
            assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
        }

    @Test
    fun `GIVEN a manual choice WHEN other fields change THEN it is respected until the account or the date change`() {
        val vm = closingViewModel(15, LocalDate(2026, 6, 20))
        assertFalse(vm.uiState.value.firstOnStatement)

        vm.setFirstOnStatement(true)
        vm.type("500")
        vm.setInstallmentCount("4")
        assertTrue(vm.uiState.value.firstOnStatement)

        vm.setDate(LocalDate(2026, 6, 21))
        assertFalse(vm.uiState.value.firstOnStatement)

        vm.setFirstOnStatement(true)
        vm.selectAccount("plain")
        vm.selectAccount("card")
        assertFalse(vm.uiState.value.firstOnStatement)
    }

    @Test
    fun `GIVEN a manual choice WHEN the repeat goes back to none THEN the form is not dirty`() {
        val vm = viewModel(accounts = closingAccounts(15))
        vm.setRepeat(EntryRepeat.Installments)
        assertFalse(vm.uiState.value.firstOnStatement)

        vm.setFirstOnStatement(true)
        vm.setRepeat(EntryRepeat.None)

        assertFalse(vm.uiState.value.dirty)
    }

    @Test
    fun `GIVEN a manual choice WHEN the day turns over with the form open THEN the choice stays`() {
        val vm = closingViewModel(15, LocalDate(2026, 6, 14))
        vm.setFirstOnStatement(false)
        assertFalse(vm.uiState.value.firstOnStatement)

        clock.today = LocalDate(2026, 6, 16)

        assertFalse(vm.uiState.value.firstOnStatement)
        assertEquals(LocalDate(2026, 6, 16), vm.uiState.value.today)
        assertEquals(LocalDate(2026, 6, 14), vm.uiState.value.form.date)
    }

    @Test
    fun `GIVEN a duplicate WHEN installments are chosen THEN the default follows the closing day of its account`() =
        runTest {
            transactions.upsert(testTransaction("t1", accountId = "card"))
            val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"), accounts = closingAccounts(15))

            vm.setRepeat(EntryRepeat.Installments)

            assertEquals(TEST_TODAY, vm.uiState.value.form.date)
            assertFalse(vm.uiState.value.firstOnStatement)
        }

    private val JUNE_CLOSING = LocalDate(2026, 6, 25)

    private fun cardFrom(settleFrom: LocalDate, closingDay: Int = 25) = FakeFinancialAccountRepository(
        listOf(
            testAccount("card", "Alfa").copy(settleInstallmentsFrom = settleFrom, statementClosingDay = closingDay),
            testAccount("plain", "Beta"),
        ),
    )

    private suspend fun TransactionEditViewModel.saveAndReadFirstStatus(
        accounts: FakeFinancialAccountRepository,
        today: LocalDate = TEST_TODAY,
    ): TransactionStatus {
        val before = transactions.stored.map { it.id }.toSet()
        save()
        val written = transactions.stored.filter { it.id !in before }
        val first = written.single { it.installmentNumber == 1 }
        return Ledger(accounts.observeAll().first(), written, today).status(first)
    }

    private suspend fun cardPurchaseStatus(purchase: LocalDate) =
        cardViewModel(purchase).saveAndReadFirstStatus(cardFrom(LocalDate(2026, 6, 1)), JUNE_CLOSING)

    private fun cardViewModel(purchase: LocalDate, settleFrom: LocalDate = LocalDate(2026, 6, 1)) =
        viewModel(accounts = cardFrom(settleFrom)).also {
            it.fill("10000", EntryRepeat.Installments)
            it.setDate(purchase)
        }

    @Test
    fun `GIVEN a future date in the current month WHEN saved THEN the first installment is on the statement`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 6, 22))

            assertTrue(vm.uiState.value.dateInFuture)
            assertTrue(vm.uiState.value.firstOnStatement)
            val status = vm.saveAndReadFirstStatus(cardFrom(LocalDate(2026, 6, 1)), JUNE_CLOSING)
            assertEquals(TransactionStatus.ON_STATEMENT, status)
        }

    @Test
    fun `GIVEN a future date WHEN the statement does not pay the first installment THEN it is saved off it`() =
        runTest {
            val accounts = cardFrom(LocalDate(2026, 6, 1))
            val nextMonth = cardViewModel(LocalDate(2026, 7, 10))
            assertTrue(nextMonth.uiState.value.dateInFuture)
            assertNotEquals(TransactionStatus.ON_STATEMENT, nextMonth.saveAndReadFirstStatus(accounts, JUNE_CLOSING))

            val afterClosingDay = cardViewModel(LocalDate(2026, 6, 28))
            assertTrue(afterClosingDay.uiState.value.dateInFuture)
            assertFalse(afterClosingDay.uiState.value.firstOnStatement)
            assertNotEquals(TransactionStatus.ON_STATEMENT, afterClosingDay.saveAndReadFirstStatus(accounts, JUNE_CLOSING))

            val chosenNext = cardViewModel(LocalDate(2026, 6, 22))
            chosenNext.setFirstOnStatement(false)
            assertNotEquals(TransactionStatus.ON_STATEMENT, chosenNext.saveAndReadFirstStatus(accounts, JUNE_CLOSING))

            val monthly = cardViewModel(LocalDate(2026, 6, 22))
            monthly.setRepeat(EntryRepeat.Monthly)
            assertFalse(monthly.uiState.value.offersStatementChoice)
        }

    @Test
    fun `GIVEN dates around the closing day WHEN saved THEN only the days before it are on the statement`() =
        runTest {
            assertEquals(TransactionStatus.ON_STATEMENT, cardPurchaseStatus(LocalDate(2026, 6, 24)))
            assertNotEquals(TransactionStatus.ON_STATEMENT, cardPurchaseStatus(LocalDate(2026, 6, 25)))
            assertNotEquals(TransactionStatus.ON_STATEMENT, cardPurchaseStatus(LocalDate(2026, 6, 26)))
        }

    @Test
    fun `GIVEN an account without a statement WHEN saved on a future date THEN the first stays pending`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 6, 22))
            vm.selectAccount("plain")

            val status = vm.saveAndReadFirstStatus(cardFrom(LocalDate(2026, 6, 1)), JUNE_CLOSING)

            assertEquals(TransactionStatus.PENDING, status)
        }

    @Test
    fun `GIVEN a purchase before the statement starts WHEN opened THEN the default is off and the paid row is off`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 5, 28))

            assertTrue(vm.uiState.value.offersStatementChoice)
            assertFalse(vm.uiState.value.firstOnStatement)
            assertFalse(vm.uiState.value.firstMonthHasNoStatement)
            assertTrue(vm.uiState.value.offersSettledChoice)
            assertFalse(vm.uiState.value.form.settled)
            val status = vm.saveAndReadFirstStatus(cardFrom(LocalDate(2026, 6, 1)), JUNE_CLOSING)
            assertEquals(TransactionStatus.ON_STATEMENT, status)
        }

    @Test
    fun `GIVEN a purchase in the month before the statement starts WHEN the switch is turned on THEN the paid row appears`() {
        val vm = cardViewModel(LocalDate(2026, 5, 28))

        vm.setFirstOnStatement(true)

        assertTrue(vm.uiState.value.firstMonthHasNoStatement)
        assertTrue(vm.uiState.value.offersSettledChoice)
        vm.setFirstOnStatement(false)
        assertFalse(vm.uiState.value.firstMonthHasNoStatement)
        assertTrue(vm.uiState.value.offersSettledChoice)
        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a month before the statement with the switch on WHEN saved paid THEN the first installment is paid by hand`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 5, 28))
            vm.setFirstOnStatement(true)
            vm.setSettled(true)

            vm.save()

            val first = transactions.stored.single { it.installmentNumber == 1 }
            assertEquals(LocalDate(2026, 5, 28), first.date)
            assertTrue(first.settled)
        }

    @Test
    fun `GIVEN a month before the statement with the switch on WHEN saved unpaid THEN the first installment is pending`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 5, 28))
            vm.setFirstOnStatement(true)
            vm.setSettled(false)

            vm.save()

            val first = transactions.stored.single { it.installmentNumber == 1 }
            assertEquals(LocalDate(2026, 5, 28), first.date)
            assertFalse(first.settled)
        }

    @Test
    fun `GIVEN the month the statement starts WHEN the switch is on THEN it is a real statement and the paid row starts off`() {
        val vm = cardViewModel(LocalDate(2026, 6, 10))

        assertTrue(vm.uiState.value.firstOnStatement)
        assertFalse(vm.uiState.value.firstMonthHasNoStatement)
        assertTrue(vm.uiState.value.offersSettledChoice)
        assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a past purchase on the next statement WHEN its statement month started THEN there is no paid choice`() =
        runTest {
            val vm = closingViewModel(15, LocalDate(2026, 4, 20))
            vm.setInstallmentCount("3")

            assertFalse(vm.uiState.value.firstOnStatement)
            assertFalse(vm.uiState.value.firstInstallmentPaysAhead)
            assertFalse(vm.uiState.value.offersSettledChoice)
            assertEquals(TransactionStatus.ON_STATEMENT, vm.saveAndReadFirstStatus(closingAccounts(15)))
        }

    @Test
    fun `GIVEN a first installment whose statement started WHEN saved THEN it is on the statement`() = runTest {
        val vm = closingViewModel(15, LocalDate(2026, 4, 20))
        vm.setInstallmentCount("3")

        vm.save()

        assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
    }

    @Test
    fun `GIVEN a purchase of today on the next statement WHEN saved THEN it is not on the statement yet`() = runTest {
        val vm = closingViewModel(15, LocalDate(2026, 6, 15))
        vm.setInstallmentCount("3")

        assertFalse(vm.uiState.value.firstOnStatement)
        assertNotEquals(TransactionStatus.ON_STATEMENT, vm.saveAndReadFirstStatus(closingAccounts(15)))
    }

    @Test
    fun `GIVEN a new entry WHEN the date steps THEN it moves one day from the current state and fast taps never lose a step`() {
        val vm = viewModel()

        repeat(3) { vm.stepDate(forward = true) }
        assertEquals(TEST_TODAY.plus(3, DateTimeUnit.DAY), vm.uiState.value.form.date)
        vm.setDate(TEST_TODAY.minus(10, DateTimeUnit.DAY))
        vm.stepDate(forward = false)

        assertEquals(TEST_TODAY.minus(11, DateTimeUnit.DAY), vm.uiState.value.form.date)
    }

    @Test
    fun `GIVEN a paid entry WHEN the date steps into the future and back THEN it turns pending and paid again like a chosen date`() {
        val vm = viewModel()

        vm.stepDate(forward = true)
        assertFalse(vm.uiState.value.form.settled)
        vm.stepDate(forward = false)

        assertTrue(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN the person turned the switch off WHEN the date steps over a future day THEN it stays pending`() {
        val vm = viewModel()
        vm.setSettled(false)

        vm.stepDate(forward = true)
        vm.stepDate(forward = false)

        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a calendar or sheet open WHEN the date steps THEN they close and the failure marks clear`() {
        val vm = viewModel()
        vm.setDatePickerVisible(true)

        vm.stepDate(forward = false)

        assertFalse(vm.uiState.value.datePickerVisible)
        assertNull(vm.uiState.value.picker)
    }

    @Test
    fun `GIVEN a balance adjustment dated today WHEN the date steps THEN it cannot go forward and can go back`() = runTest {
        seedAdjustment()
        val viewModel = viewModel(key("adj"))
        assertFalse(viewModel.uiState.value.canStepToNextDay)
        assertTrue(viewModel.uiState.value.canStepToPreviousDay)

        viewModel.stepDate(forward = true)
        assertEquals(TEST_TODAY, viewModel.uiState.value.form.date)
        viewModel.stepDate(forward = false)
        assertTrue(viewModel.uiState.value.canStepToNextDay)
        viewModel.stepDate(forward = true)

        assertEquals(TEST_TODAY, viewModel.uiState.value.form.date)
    }

    @Test
    fun `GIVEN a monthly entry on the earliest start WHEN the date steps THEN it cannot go back and can go forward`() {
        val vm = viewModel()
        vm.fill("5000", EntryRepeat.Monthly)
        val earliest = earliestMonthlyStart(TEST_TODAY)
        vm.setDate(earliest)
        assertFalse(vm.uiState.value.canStepToPreviousDay)

        vm.stepDate(forward = false)
        assertEquals(earliest, vm.uiState.value.form.date)
        vm.stepDate(forward = true)

        assertEquals(earliest.plus(1, DateTimeUnit.DAY), vm.uiState.value.form.date)
        assertTrue(vm.uiState.value.canStepToPreviousDay)
    }

    @Test
    fun `GIVEN a plain entry WHEN reading the step limits THEN both directions are open`() {
        val vm = viewModel()

        assertTrue(vm.uiState.value.canStepToPreviousDay)
        assertTrue(vm.uiState.value.canStepToNextDay)
    }

    @Test
    fun `GIVEN a stored entry WHEN its date steps THEN the form is dirty and saving writes the new date`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
        assertFalse(vm.uiState.value.dirty)

        vm.stepDate(forward = false)

        assertTrue(vm.uiState.value.dirty)
        vm.save()
        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), transactions.get("t1")!!.date)
    }

    @Test
    fun `GIVEN a duplicate WHEN its date steps THEN the copy moves and the original stays`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))

        vm.stepDate(forward = false)

        assertEquals(TEST_TODAY.minus(1, DateTimeUnit.DAY), vm.uiState.value.form.date)
        assertEquals(TEST_TODAY, transactions.get("t1")!!.date)
    }

    @Test
    fun `GIVEN an occurrence edited only itself WHEN the date steps THEN the occurrence moves one day`() = runTest {
        seedWithPaid()
        val viewModel = seriesViewModel("p2", SeriesScope.THIS_ONLY, entryId = "new-series")
        val start = viewModel.uiState.value.form.date!!

        viewModel.stepDate(forward = true)
        viewModel.stepDate(forward = true)
        viewModel.stepDate(forward = false)

        assertEquals(start.plus(1, DateTimeUnit.DAY), viewModel.uiState.value.form.date)
        assertTrue(viewModel.uiState.value.dirty)
    }

    @Test
    fun `GIVEN installments WHEN the count steps THEN it moves one at a time inside two to ninety nine`() {
        val vm = viewModel()
        vm.fill("3000", EntryRepeat.Installments)
        assertNull(vm.uiState.value.form.steppedInstallments(forward = false))

        vm.stepInstallments(forward = false)
        assertEquals("2", vm.uiState.value.form.installmentCount)
        repeat(3) { vm.stepInstallments(forward = true) }
        assertEquals("5", vm.uiState.value.form.installmentCount)
        vm.stepInstallments(forward = false)
        assertEquals("4", vm.uiState.value.form.installmentCount)
        vm.setInstallmentCount("99")
        assertNull(vm.uiState.value.form.steppedInstallments(forward = true))
        vm.stepInstallments(forward = true)
        assertEquals("99", vm.uiState.value.form.installmentCount)
        vm.stepInstallments(forward = false)

        assertEquals("98", vm.uiState.value.form.installmentCount)
    }

    @Test
    fun `GIVEN an invalid installment count WHEN it steps THEN it comes back inside the limits`() {
        val vm = viewModel()
        vm.fill("3000", EntryRepeat.Installments)
        vm.setInstallmentCount("150")
        assertNotNull(vm.uiState.value.installmentError)

        vm.stepInstallments(forward = true)
        assertEquals("150", vm.uiState.value.form.installmentCount)
        vm.stepInstallments(forward = false)

        assertEquals("99", vm.uiState.value.form.installmentCount)
        assertNull(vm.uiState.value.installmentError)
    }

    @Test
    fun `GIVEN an empty installment count WHEN it steps THEN it starts at the minimum`() {
        val vm = viewModel()
        vm.fill("3000", EntryRepeat.Installments)
        vm.setInstallmentCount("")
        assertNull(vm.uiState.value.form.steppedInstallments(forward = false))

        vm.stepInstallments(forward = true)

        assertEquals("2", vm.uiState.value.form.installmentCount)
    }

    @Test
    fun `GIVEN an installment purchase WHEN the count steps THEN the preview and the last installment follow`() {
        val vm = viewModel()
        vm.fill("3000", EntryRepeat.Installments)
        val before = (vm.uiState.value.installmentPlan as FinanceResult.Success).value

        vm.stepInstallments(forward = true)
        vm.stepInstallments(forward = true)

        val after = (vm.uiState.value.installmentPlan as FinanceResult.Success).value
        assertEquals(2, before.parts.size)
        assertEquals(4, after.parts.size)
        assertEquals(3_000L, after.totalCents)
        assertTrue(after.lastDate > before.lastDate)
    }

    @Test
    fun `GIVEN a stored plain entry WHEN it becomes installments and the count steps THEN the conversion uses the stepped count`() =
        runTest {
            transactions.upsert(testTransaction("t1", amountCents = -3_000L))
            val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
            vm.setRepeat(EntryRepeat.Installments)

            vm.stepInstallments(forward = true)

            assertEquals("3", vm.uiState.value.form.installmentCount)
            assertEquals(3, (vm.uiState.value.installmentPlan as FinanceResult.Success).value.parts.size)
        }

    @Test
    fun `GIVEN an entry saved WHEN the stepper taps again THEN nothing changes`() {
        val vm = viewModel()
        vm.fill("3000", EntryRepeat.Installments)
        vm.save()
        assertTrue(vm.uiState.value.formStatus.saved)
        val saved = vm.uiState.value.form

        vm.stepInstallments(forward = true)
        vm.stepDate(forward = true)

        assertEquals(saved, vm.uiState.value.form)
    }

    private val aheadDate = LocalDate(2026, 7, 20)

    private fun aheadViewModel(date: LocalDate = aheadDate) = viewModel().also {
        it.fill("10000", EntryRepeat.Installments)
        it.setDate(date)
    }

    @Test
    fun `GIVEN installments on a future date WHEN opened THEN the paid switch is offered and off`() {
        listOf(TEST_TODAY.plus(1, DateTimeUnit.DAY), aheadDate).forEach { date ->
            val state = aheadViewModel(date).uiState.value

            assertTrue(state.firstInstallmentPaysAhead)
            assertTrue(state.offersSettledChoice)
            assertFalse(state.form.settled)
        }
    }

    @Test
    fun `GIVEN installments on a future date WHEN the switch is turned on and saved THEN only the first is paid on its own date`() =
        runTest {
            val vm = aheadViewModel()

            vm.setSettled(true)
            assertTrue(vm.uiState.value.form.settled)
            vm.save()

            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertTrue(stored.first().settled)
            assertEquals(aheadDate, stored.first().date)
            assertTrue(stored.drop(1).all { !it.settled })
        }

    @Test
    fun `GIVEN installments on a future date WHEN saved without touching the switch THEN none is paid`() = runTest {
        val vm = aheadViewModel()

        vm.save()

        assertTrue(transactions.stored.isNotEmpty())
        assertTrue(transactions.stored.all { !it.settled })
    }

    @Test
    fun `GIVEN the switch turned on in the future WHEN the date changes to another future day THEN it goes back to off`() {
        val vm = aheadViewModel()
        vm.setSettled(true)

        vm.setDate(aheadDate.plus(1, DateTimeUnit.DAY))

        assertFalse(vm.uiState.value.form.settled)
        assertTrue(vm.uiState.value.offersSettledChoice)
    }

    @Test
    fun `GIVEN a future date WHEN the date goes back to today THEN the default paid choice is back and a changed date never turns it on in the future`() {
        val vm = aheadViewModel()

        vm.setDate(TEST_TODAY)
        assertTrue(vm.uiState.value.form.settled)
        vm.setDate(aheadDate)
        assertFalse(vm.uiState.value.form.settled)
        vm.setDate(TEST_TODAY.plus(1, DateTimeUnit.MONTH))
        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a monthly entry on a future date WHEN the switch is tried THEN it stays refused`() = runTest {
        val vm = viewModel()
        vm.fill("5000", EntryRepeat.Monthly)
        vm.setDate(TEST_TODAY.plus(1, DateTimeUnit.DAY))

        assertFalse(vm.uiState.value.firstInstallmentPaysAhead)
        assertFalse(vm.uiState.value.offersSettledChoice)
        vm.setSettled(true)
        vm.save()

        assertFalse(vm.uiState.value.form.settled)
        assertTrue(transactions.stored.all { !it.settled })
    }

    @Test
    fun `GIVEN the first installment going to the next statement WHEN turned on THEN it is paid on its own date and keeps its mark`() =
        runTest {
            val vm = cardViewModel(LocalDate(2026, 6, 28))
            assertTrue(vm.uiState.value.offersSettledChoice)
            assertFalse(vm.uiState.value.form.settled)

            vm.setSettled(true)
            vm.save()

            val first = transactions.stored.single { it.installmentNumber == 1 }
            assertTrue(first.onNextStatement)
            assertEquals(LocalDate(2026, 6, 28), first.date)
            assertTrue(first.settled)
            assertTrue(transactions.stored.filter { it.installmentNumber != 1 }.all { !it.settled })
        }

    @Test
    fun `GIVEN a purchase of today WHEN the statement choice goes to the next one THEN the paid switch is offered off and a toggle never turns it on`() {
        val vm = cardViewModel(TEST_TODAY)
        assertTrue(vm.uiState.value.offersSettledChoice)
        assertFalse(vm.uiState.value.form.settled)

        vm.setFirstOnStatement(false)
        assertTrue(vm.uiState.value.offersSettledChoice)
        assertFalse(vm.uiState.value.form.settled)
        vm.setSettled(true)
        vm.setFirstOnStatement(true)
        vm.setFirstOnStatement(false)

        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a purchase of today on the next statement WHEN saved without the switch THEN nothing is paid`() = runTest {
        val vm = cardViewModel(TEST_TODAY)
        vm.setFirstOnStatement(false)

        vm.save()

        assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
    }

    @Test
    fun `GIVEN a pending installment dated in the future WHEN edited only this THEN the switch pays it ahead and keeps the date`() =
        runTest {
            seedInstallments()
            val viewModel = seriesViewModel("i3", SeriesScope.THIS_ONLY, entryId = "new-series")
            assertEquals(OccurrencePayment.PENDING, viewModel.uiState.value.payment)
            assertTrue(viewModel.uiState.value.offersSettledChoice)

            viewModel.setSettled(true)
            assertTrue(viewModel.uiState.value.form.settled)
            viewModel.save()

            assertTrue(transactions.get("i3")!!.settled)
            assertEquals(LocalDate(2026, 7, 10), transactions.get("i3")!!.date)
        }

    @Test
    fun `GIVEN a saved pending entry on a future date WHEN repeated in installments THEN the first can be paid ahead`() =
        runTest {
            transactions.upsert(testTransaction("t1", amountCents = -9_000L, date = aheadDate, settled = false))
            val viewModel = viewModel(key("t1"))

            viewModel.setRepeat(EntryRepeat.Installments)
            assertTrue(viewModel.uiState.value.offersSettledChoice)
            assertFalse(viewModel.uiState.value.form.settled)
            viewModel.setSettled(true)
            viewModel.save()

            assertTrue(transactions.get("t1")!!.settled)
            assertEquals(aheadDate, transactions.get("t1")!!.date)
        }

    @Test
    fun `GIVEN the accounts read fails WHEN the form is open THEN the person is told once and keeps what was typed`() =
        runTest {
            val broken = object : FinancialAccountRepository by accounts {
                override fun observeAll(): Flow<List<FinancialAccount>> = flow {
                    emit(accounts.observeAll().first())
                    throw IllegalStateException("read")
                }
            }
            val viewModel = viewModel(accounts = broken)

            viewModel.type("1250")

            assertEquals(1_250L, viewModel.uiState.value.form.amount.magnitudeCents)
            assertEquals(listOf(TransactionMessage.ReadFailed), messenger.shown.map { it.message })
        }

    @Test
    fun `GIVEN a paid yearly entry WHEN saved THEN this and next year exist and undo removes them`() = runTest {
        val vm = viewModel()
        vm.fill("5000", EntryRepeat.Yearly)

        vm.save()

        val stored = transactions.stored.sortedBy { it.date }
        assertEquals(SeriesKind.YEARLY, seriesRepository.stored.single().kind)
        assertEquals(
            listOf(TEST_TODAY, TEST_TODAY.plus(1, DateTimeUnit.YEAR), TEST_TODAY.plus(2, DateTimeUnit.YEAR)),
            stored.map { it.date },
        )
        assertTrue(stored.first().settled)
        assertFalse(stored.last().settled)
        assertEquals(TransactionMessage.YearlySaved, messenger.shown.single().message)
        messenger.shown.single().undo!!.invoke()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN an income WHEN choosing yearly THEN it is accepted and saved as income`() = runTest {
        val vm = viewModel()
        vm.setType(TransactionType.INCOME)
        vm.type("5000")
        vm.selectCategory(vm.uiState.value.categories.first().id)
        vm.setRepeat(EntryRepeat.Yearly)

        assertEquals(EntryRepeat.Yearly, vm.uiState.value.form.repeat)
    }

    @Test
    fun `GIVEN a paid date two years back WHEN choosing yearly THEN only the other past year is overdue`() = runTest {
        val vm = viewModel()
        vm.fill("5000", EntryRepeat.Yearly)
        val start = TEST_TODAY.minus(2, DateTimeUnit.YEAR)

        vm.setDate(start)

        assertEquals(start, vm.uiState.value.monthlyStart)
        assertEquals(1, vm.uiState.value.overdueOnCreation)
    }

    @Test
    fun `GIVEN a yearly occurrence WHEN editing it THEN the screen knows the series is yearly`() = runTest {
        val creating = viewModel()
        creating.fill("5000", EntryRepeat.Yearly)
        creating.save()
        val id = transactions.stored.minBy { it.date }.id

        val vm = seriesViewModel(id, SeriesScope.THIS_ONLY, entryId = "new-series")

        assertEquals(SeriesKind.YEARLY, vm.uiState.value.series?.stored?.kind)
        assertEquals(false, vm.uiState.value.series?.installment)
    }

    private fun purchaseOnCard(settleFrom: LocalDate = LocalDate(2026, 1, 1)) =
        viewModel(accounts = cardAccounts(settleFrom)).also { it.fill("10000", EntryRepeat.Installments) }

    @Test
    fun `GIVEN a purchase on a statement WHEN automatic payment is turned off THEN the first starts paid and is saved so`() =
        runTest {
            val vm = purchaseOnCard()
            assertTrue(vm.uiState.value.offersAutoSettleChoice)
            assertTrue(vm.uiState.value.form.autoSettle)
            assertTrue(vm.uiState.value.offersSettledChoice)
            assertFalse(vm.uiState.value.form.settled)

            vm.setAutoSettle(false)

            assertTrue(vm.uiState.value.offersSettledChoice)
            assertTrue(vm.uiState.value.form.settled)
            vm.save()
            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertEquals(listOf(true, false), stored.map { it.settled })
            assertTrue(stored.none { it.autoSettle })
        }

    @Test
    fun `GIVEN the first on the next statement WHEN switching the payment THEN the check returns to each default`() =
        runTest {
            val vm = purchaseOnCard()
            vm.setFirstOnStatement(false)
            assertFalse(vm.uiState.value.form.settled)

            vm.setAutoSettle(false)
            assertTrue(vm.uiState.value.form.settled)
            vm.setSettled(false)
            assertFalse(vm.uiState.value.form.settled)

            vm.setAutoSettle(true)
            assertFalse(vm.uiState.value.form.settled)
            vm.setSettled(true)
            vm.setAutoSettle(false)
            assertTrue(vm.uiState.value.form.settled)
        }

    @Test
    fun `GIVEN a purchase paid by hand WHEN the date is in the future THEN the first is not marked alone`() = runTest {
        val vm = purchaseOnCard()
        vm.setAutoSettle(false)

        vm.setDate(TEST_TODAY.plus(1, DateTimeUnit.MONTH))

        assertTrue(vm.uiState.value.offersSettledChoice)
        assertFalse(vm.uiState.value.form.settled)
    }

    @Test
    fun `GIVEN a purchase paid by hand WHEN the account loses the statement THEN the choice has no effect`() = runTest {
        val vm = purchaseOnCard()
        vm.setAutoSettle(false)

        vm.selectAccount("plain")

        assertFalse(vm.uiState.value.offersAutoSettleChoice)
        vm.save()
        assertTrue(transactions.stored.all { it.autoSettle })
    }

    @Test
    fun `GIVEN a saved entry WHEN duplicated THEN automatic payment starts on`() = runTest {
        transactions.upsert(testTransaction("source", accountId = "card"))

        val vm = viewModel(
            key = TransactionEditNavKey(duplicateOfId = "source", entryId = "copy"),
            accounts = cardAccounts(),
        )

        assertTrue(vm.uiState.value.form.autoSettle)
    }

    @Test
    fun `GIVEN a new entry typed WHEN the screen is recreated THEN it comes back and saves a single entry`() = runTest {
        val savedState = SavedStateHandle()
        val key = TransactionEditNavKey(entryId = "fresh")
        val typed = viewModel(key, savedState = savedState)
        typed.type("1234")
        typed.setDescription("Padaria")

        val restored = viewModel(key, savedState = savedState)

        assertEquals(1_234L, restored.uiState.value.form.amount.magnitudeCents)
        assertEquals("Padaria", restored.uiState.value.form.description)
        assertTrue(restored.uiState.value.dirty)
        assertTrue(QuickField.Amount in restored.uiState.value.quick.touched)

        restored.selectCategory("food", fromTile = true)
        restored.save()

        assertEquals(1, transactions.stored.size)
        assertNull(savedState.get<String>("entry_draft"))
    }

    @Test
    fun `GIVEN an entry being edited WHEN the screen is recreated THEN the typed change comes back`() = runTest {
        transactions.upsert(testTransaction("t1", amountCents = -900L))
        val savedState = SavedStateHandle()
        val key = TransactionEditNavKey(transactionId = "t1")
        viewModel(key, savedState = savedState).setDescription("Mercado")

        val restored = viewModel(key, savedState = savedState)

        assertEquals("Mercado", restored.uiState.value.form.description)
        assertTrue(restored.uiState.value.dirty)
    }

    @Test
    fun `GIVEN a draft of an entry WHEN the stored entry changed meanwhile THEN the stored one is shown`() = runTest {
        transactions.upsert(testTransaction("t1", amountCents = -900L))
        val savedState = SavedStateHandle()
        val key = TransactionEditNavKey(transactionId = "t1")
        viewModel(key, savedState = savedState).setDescription("Mercado")
        transactions.upsert(testTransaction("t1", amountCents = -5_000L))

        val restored = viewModel(key, savedState = savedState)

        assertEquals(5_000L, restored.uiState.value.form.amount.magnitudeCents)
        assertFalse(restored.uiState.value.dirty)
        assertNull(savedState.get<String>("entry_draft"))
        assertEquals(listOf(TransactionMessage.DraftDiscarded), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN a draft equal to the stored entry WHEN it comes back THEN nothing is said`() = runTest {
        transactions.upsert(testTransaction("t1", amountCents = -900L))
        val savedState = SavedStateHandle()
        val key = TransactionEditNavKey(transactionId = "t1")
        viewModel(key, savedState = savedState).setDescription("Mercado")
        transactions.upsert(testTransaction("t1", amountCents = -900L).copy(description = "Mercado"))

        viewModel(key, savedState = savedState)

        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN an untouched draft WHEN the month turns THEN it comes back clean with the new payment`() = runTest {
        givenInstallmentOfNextMonth()
        val savedState = SavedStateHandle()
        val key = key("t1").copy(editsSeries = true)
        val opened = viewModel(key, accounts = cardAccounts(), savedState = savedState)
        assertFalse(opened.uiState.value.form.settled)
        opened.setPicker(EntryPicker.Category)
        opened.createCategory()
        assertNotNull(savedState.get<String>("entry_draft"))
        val afterDeath = savedState.copyOfDraft()
        clock.today = LocalDate(2026, 7, 31)

        val restored = viewModel(key, accounts = cardAccounts(), savedState = afterDeath)

        assertTrue(restored.uiState.value.form.settled)
        assertFalse(restored.uiState.value.dirty)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN a draft with a typed description WHEN the month turns THEN it is kept`() = runTest {
        givenInstallmentOfNextMonth()
        val savedState = SavedStateHandle()
        val key = key("t1").copy(editsSeries = true)
        viewModel(key, accounts = cardAccounts(), savedState = savedState).setDescription("Mercado")
        val afterDeath = savedState.copyOfDraft()
        clock.today = LocalDate(2026, 7, 31)

        val restored = viewModel(key, accounts = cardAccounts(), savedState = afterDeath)

        assertEquals("Mercado", restored.uiState.value.form.description)
        assertTrue(restored.uiState.value.form.settled)
        assertTrue(restored.uiState.value.dirty)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN the payment switched on a single entry WHEN the screen is recreated THEN the choice stays`() =
        runTest {
            transactions.upsert(testTransaction("t1", amountCents = -900L))
            val savedState = SavedStateHandle()
            val key = TransactionEditNavKey(transactionId = "t1")
            val opened = viewModel(key, savedState = savedState)
            val stored = opened.uiState.value.form.settled
            opened.setSettled(!stored)
            val afterDeath = savedState.copyOfDraft()
        clock.today = TEST_TODAY.plus(1, DateTimeUnit.MONTH)

            val restored = viewModel(key, savedState = afterDeath)

            assertEquals(!stored, restored.uiState.value.form.settled)
            assertTrue(restored.uiState.value.dirty)
            assertTrue(messenger.shown.isEmpty())
        }

    /** The draft as another process reads it: the screen that wrote it sees no later change. */
    private fun SavedStateHandle.copyOfDraft() =
        SavedStateHandle(mapOf("entry_draft" to assertNotNull(get<String>("entry_draft"))))

    @Test
    fun `GIVEN an awaiting installment marked as paid on the eve WHEN the closing day arrives THEN the form is clean`() =
        runTest {
            seedInstallments(account = "card")
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = closingAccounts(25), entryId = "new-series")
            clock.today = LocalDate(2026, 6, 24)
            assertEquals(OccurrencePayment.PENDING, viewModel.uiState.value.payment)
            viewModel.setSettled(true)
            assertTrue(viewModel.uiState.value.dirty)

            clock.today = LocalDate(2026, 6, 25)

            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
            assertFalse(viewModel.uiState.value.dirty)
        }

    @Test
    fun `GIVEN a pending installment already awaiting WHEN moved to another awaited statement THEN there is no warning`() =
        runTest {
            seedInstallments(account = "card")
            transactions.upsert(transactions.get("i3")!!.copy(date = LocalDate(2026, 8, 10)))
            val viewModel =
                seriesViewModel("i3", SeriesScope.THIS_ONLY, accounts = closingAccounts(25), entryId = "new-series")

            viewModel.setDate(LocalDate(2026, 6, 20))

            assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)
            assertEquals(0, viewModel.uiState.value.statementPaidAfterAwaiting)
        }

    @Test
    fun `GIVEN a plain account series WHEN moved to a card that still awaits THEN the warning says it awaits`() =
        runTest {
            seedInstallments()
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = closingAccounts(25), entryId = "new-series")

            viewModel.selectAccount("card")

            assertEquals(1, viewModel.uiState.value.installmentsCountingAsPaid)
            assertTrue(viewModel.uiState.value.statementMovesAwait)
            assertEquals(0, viewModel.uiState.value.statementPaidAfterAwaiting)
        }

    @Test
    fun `GIVEN an awaiting installment WHEN moved to a card already closed THEN the warning says it counts as paid`() =
        runTest {
            val accounts = FakeFinancialAccountRepository(
                listOf(
                    testAccount("card", "Alfa").copy(
                        settleInstallmentsFrom = LocalDate(2026, 1, 1),
                        statementClosingDay = 25,
                    ),
                    testAccount("closed", "Beta").copy(
                        settleInstallmentsFrom = LocalDate(2026, 1, 1),
                        statementClosingDay = 12,
                    ),
                ),
            )
            seedInstallments(account = "card")
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = accounts, entryId = "new-series")

            viewModel.selectAccount("closed")

            assertEquals(1, viewModel.uiState.value.statementPaidAfterAwaiting)
            assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)
        }

    @Test
    fun `GIVEN an installment paid by hand WHEN moved to a card THEN there is no statement warning`() =
        runTest {
            seedInstallments(firstPaid = true)
            val viewModel =
                seriesViewModel("i1", SeriesScope.THIS_ONLY, accounts = closingAccounts(25), entryId = "new-series")

            viewModel.selectAccount("card")

            assertEquals(0, viewModel.uiState.value.installmentsCountingAsPaid)
            assertEquals(0, viewModel.uiState.value.statementPaidAfterAwaiting)
        }

    @Test
    fun `GIVEN a purchase of the month before the closing WHEN opened THEN the first is offered unpaid and can be paid ahead`() =
        runTest {
            val vm = closingViewModel(25, LocalDate(2026, 6, 14))

            assertTrue(vm.uiState.value.offersSettledChoice)
            assertTrue(vm.uiState.value.firstInstallmentPaysAhead)
            assertFalse(vm.uiState.value.form.settled)
            vm.setSettled(true)
            vm.save()

            val first = transactions.stored.single { it.installmentNumber == 1 }
            assertTrue(first.settled)
            assertEquals(LocalDate(2026, 6, 14), first.date)
        }

    @Test
    fun `GIVEN an open awaiting installment edit WHEN the closing day arrives THEN reach and warning follow the day`() =
        runTest {
            seedInstallments()
            transactions.upsert(transactions.get("i2")!!.copy(date = LocalDate(2026, 12, 10)))
            clock.today = LocalDate(2026, 12, 24)
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_AND_NEXT, accounts = closingAccounts(25))
            viewModel.setDescription("Mercado")
            viewModel.selectAccount("card")
            val awaitingBefore = viewModel.uiState.value.statementMovesAwait

            clock.today = LocalDate(2026, 12, 25)

            assertTrue(awaitingBefore)
            assertFalse(viewModel.uiState.value.statementMovesAwait)
            assertEquals("Mercado", viewModel.uiState.value.form.description)
            assertEquals(SeriesScope.THIS_AND_NEXT, viewModel.uiState.value.series?.scope)
        }

    @Test
    fun `GIVEN an untouched installment edit WHEN only the day turns to the closing day THEN it stays clean`() =
        runTest {
            seedInstallments(account = "card")
            clock.today = LocalDate(2026, 6, 24)
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = closingAccounts(25), entryId = "new-series")
            val reachesBefore = viewModel.uiState.value.series?.reaches

            clock.today = LocalDate(2026, 6, 25)

            assertFalse(viewModel.uiState.value.dirty)
            assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
            assertNotEquals(reachesBefore, viewModel.uiState.value.series?.reaches)
        }

    @Test
    fun `GIVEN the day turns before the entry loads WHEN it loads THEN it uses the new day`() = runTest {
        seedInstallments(account = "card")
        val gate = CompletableDeferred<Unit>()
        clock.today = LocalDate(2026, 6, 24)
        val viewModel = viewModel(
            TransactionEditNavKey(transactionId = "i2", entryId = "new-series", editsSeries = true),
            accounts = closingAccounts(25),
            awaitFirstSync = { gate.await() },
        )

        clock.today = LocalDate(2026, 6, 25)
        gate.complete(Unit)

        assertEquals(OccurrencePayment.ON_STATEMENT, viewModel.uiState.value.payment)
        assertFalse(viewModel.uiState.value.dirty)
    }

    @Test
    fun `GIVEN a plain account series WHEN moved to a card already closed THEN the warning says it counts as paid`() =
        runTest {
            seedInstallments()
            val viewModel =
                seriesViewModel("i2", SeriesScope.THIS_ONLY, accounts = closingAccounts(12), entryId = "new-series")

            viewModel.selectAccount("card")

            assertEquals(1, viewModel.uiState.value.installmentsCountingAsPaid)
            assertFalse(viewModel.uiState.value.statementMovesAwait)
            assertEquals(0, viewModel.uiState.value.statementPaidAfterAwaiting)
        }

    private suspend fun givenInstallmentOfNextMonth() = seriesRepository.apply(
        SeriesWrite(
            series = seriesOf(day = 15, account = "card"),
            upserts = listOf(
                occurrence("t1", YearMonth(2026, 7), TEST_TODAY.plus(1, DateTimeUnit.MONTH), account = "card")
                    .copy(installmentNumber = 2),
            ),
            at = TEST_NOW,
        ),
    )

    @Test
    fun `GIVEN a draft of an entry WHEN the entry was deleted THEN it is not found and the draft goes`() = runTest {
        transactions.upsert(testTransaction("t1"))
        val savedState = SavedStateHandle()
        val key = TransactionEditNavKey(transactionId = "t1")
        viewModel(key, savedState = savedState).setDescription("Mercado")
        transactions.delete("t1", TEST_NOW)

        val restored = viewModel(key, savedState = savedState)

        assertEquals(EntryStatus.NotFound, restored.uiState.value.status)
        assertNull(savedState.get<String>("entry_draft"))
    }

    @Test
    fun `GIVEN a typed entry WHEN discarded THEN the draft goes`() = runTest {
        val savedState = SavedStateHandle()
        val vm = viewModel(savedState = savedState)
        vm.type("100")
        assertNotNull(savedState.get<String>("entry_draft"))

        vm.requestClose()
        vm.discard()

        assertNull(savedState.get<String>("entry_draft"))
    }

    @Test
    fun `GIVEN an untouched form WHEN opened THEN no draft is kept`() = runTest {
        val savedState = SavedStateHandle()

        viewModel(savedState = savedState)

        assertNull(savedState.get<String>("entry_draft"))
    }

    private val namedCategories = FakeCategoryRepository(
        listOf(
            testCategory("z").copy(name = "Zoológico"),
            testCategory("w").copy(name = "Água"),
            testCategory("m").copy(name = "Mercado"),
            testCategory("s").copy(name = "Saúde"),
            testCategory("p", CategoryFlow.INCOME).copy(name = "Salário"),
        ),
    )

    @Test
    fun `GIVEN accented names WHEN listing the picker THEN the expense ones come in alphabetical order`() {
        val vm = viewModel(categories = namedCategories)

        assertEquals(listOf("Água", "Mercado", "Saúde", "Zoológico"), vm.uiState.value.pickerCategories.map { it.name })
    }

    @Test
    fun `GIVEN a query without accents WHEN searching the picker THEN accented names match and reopening clears it`() {
        val vm = viewModel(categories = namedCategories)
        vm.setPicker(EntryPicker.Category)

        vm.setCategoryQuery(" sau ")
        assertEquals(listOf("Saúde"), vm.uiState.value.pickerCategories.map { it.name })

        vm.setCategoryQuery("xyz")
        assertTrue(vm.uiState.value.pickerCategories.isEmpty())

        vm.setPicker(null)
        vm.setPicker(EntryPicker.Category)
        assertEquals("", vm.uiState.value.categoryQuery)
    }
}
