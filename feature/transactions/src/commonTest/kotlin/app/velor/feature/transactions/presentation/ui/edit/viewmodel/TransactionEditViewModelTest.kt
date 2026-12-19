package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.router.navkey.transactions.TransactionEntryKind
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val ids = SequentialIdGenerator()
    private val savedState = SavedStateHandle()

    private fun viewModel(
        key: TransactionEditNavKey = TransactionEditNavKey(),
        handle: SavedStateHandle = savedState,
    ) = TransactionEditViewModel(
        key = key,
        savedState = handle,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        defaultAccount = GetDefaultEntryAccountUseCase(accounts, transactions, Dispatchers.Unconfined),
        messenger = messenger,
        clock = clock,
        ids = ids,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
    )

    private fun TransactionEditViewModel.type(digits: String) = digits.forEach { pressAmountKey(AmountKey.Digits("$it")) }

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
    fun `GIVEN shortcut arguments WHEN opened THEN the account and the type are preselected`() {
        val state = viewModel(TransactionEditNavKey(accountId = "b", kind = TransactionEntryKind.TRANSFER)).uiState.value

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
    fun `GIVEN a stored entry with a deleted category WHEN edited THEN it shows Outros and undo restores the original`() =
        runTest {
            transactions.upsert(testTransaction("t1", categoryId = "gone", amountCents = -900L))
            val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
            assertEquals("other", vm.uiState.value.form.categoryId)
            assertTrue(vm.uiState.value.form.amount.prefilled)

            vm.type("1200")
            vm.save()

            assertEquals(-1_200L, transactions.get("t1")!!.amountCents)
            assertEquals("other", transactions.get("t1")!!.categoryId)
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
        fun open(repository: FakeFinancialAccountRepository, key: TransactionEditNavKey) = TransactionEditViewModel(
            key, SavedStateHandle(), analyticSender, repository, categories, transactions,
            SaveTransactionUseCase(transactions, repository, categories, clock),
            UndoSaveTransactionUseCase(transactions, clock),
            GetDefaultEntryAccountUseCase(repository, transactions, Dispatchers.Unconfined),
            messenger, clock, ids, AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        )

        assertEquals(EntryStatus.NoAccounts, open(empty, TransactionEditNavKey()).uiState.value.status)
        val transfer = open(single, TransactionEditNavKey(kind = TransactionEntryKind.TRANSFER))
        assertTrue(transfer.uiState.value.transferBlocked)
        transfer.type("100")
        transfer.save()
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a draft in the saved state WHEN the view model is recreated THEN it is restored and discard clears it`() {
        val first = viewModel()
        first.type("777")
        first.setDescription("padaria")
        first.selectCategory("food")

        val second = viewModel()

        assertEquals(777L, second.uiState.value.form.amount.magnitudeCents)
        assertEquals("padaria", second.uiState.value.form.description)
        assertEquals("food", second.uiState.value.form.categoryId)
        assertTrue(second.uiState.value.dirty)
        second.discard()
        assertEquals(0L, viewModel().uiState.value.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a category created on the way WHEN it appears in the repository THEN it is selected`() = runTest {
        val vm = viewModel()
        vm.createCategory()
        val newId = "id-2"

        categories.upsert(Category(newId, "Pets", "PT", CategoryFlow.EXPENSE, createdAt = TEST_NOW, updatedAt = TEST_NOW))

        assertEquals(newId, vm.uiState.value.form.categoryId)
    }
}
