package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.navkey.transactions.SeriesEditScope
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionEditCurrencyTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            testAccount("a", "Alfa").copy(openingBalanceCents = 100_000L),
            testAccount("b", "Beta"),
            testAccount("w", "Wise", currency = "USD"),
            testAccount("w2", "Wise Dois", currency = "USD"),
            testAccount("e", "Euro", currency = "EUR"),
        ),
    )
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("pay", CategoryFlow.INCOME)),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val ids = SequentialIdGenerator()

    private fun viewModel(key: TransactionEditNavKey = TransactionEditNavKey()) = TransactionEditViewModel(
        key = key,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        institutions = FakeInstitutionRepository(),
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
        ),
        seriesRepository = seriesRepository,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        createSeries = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids),
        undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, transactions, clock),
        editSeries = EditSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, categories, clock),
        convertToSeries = ConvertToSeriesUseCase(seriesRepository, transactions, accounts, categories, clock, SequentialIdGenerator()),
        editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, transactions)),
        messenger = messenger,
        clock = clock,
        ids = ids,
        interpretQuickEntry = InterpretQuickEntryUseCase(),
        quickEntryContext = GetQuickEntryContextUseCase(
            accounts, categories, transactions, clock, Dispatchers.Unconfined,
        ),
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        savedState = SavedStateHandle(),
    )

    private fun TransactionEditViewModel.type(digits: String) =
        digits.forEach { pressAmountKey(AmountKey.Digits("$it")) }

    private fun TransactionEditViewModel.chooseOrigin(id: String) {
        setPicker(EntryPicker.Account)
        selectAccount(id)
    }

    private fun TransactionEditViewModel.chooseDestination(id: String) {
        setPicker(EntryPicker.To)
        selectAccount(id)
    }

    private fun transferToDollars(): TransactionEditViewModel {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)
        vm.chooseDestination("w")
        return vm
    }

    private fun storedCrossTransfer() = testTransaction(
        "t1",
        accountId = "a",
        categoryId = null,
        amountCents = -54_000L,
        type = TransactionType.TRANSFER,
        counterAccountId = "w",
        counterAmountCents = 10_000L,
    )

    @Test
    fun `GIVEN accounts in two currencies WHEN the entry account changes THEN the currency follows it`() {
        val vm = viewModel()
        assertEquals("BRL", vm.uiState.value.currency)

        vm.chooseOrigin("w")

        assertEquals("USD", vm.uiState.value.currency)
    }

    @Test
    fun `GIVEN a typed amount WHEN the account changes to another currency THEN the number stays with a notice`() {
        val vm = viewModel()
        vm.type("1000")

        vm.chooseOrigin("w")

        assertEquals(1000L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals("USD", vm.uiState.value.currencyNotice)
        vm.type("5")
        assertNull(vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN no amount or the same currency WHEN the account changes THEN there is no notice`() {
        val vm = viewModel()

        vm.chooseOrigin("w")
        assertNull(vm.uiState.value.currencyNotice)

        vm.type("1000")
        vm.chooseOrigin("w2")
        assertNull(vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN a series in dollars WHEN picking the account THEN only accounts of that currency are offered`() =
        runTest {
            seriesRepository.apply(
                SeriesWrite(
                    series = dollarSeries(),
                    upserts = listOf(dollarOccurrence()),
                    at = TEST_NOW,
                ),
            )
            val vm = viewModel(
                TransactionEditNavKey(transactionId = "m1", seriesScope = SeriesEditScope.THIS_AND_NEXT),
            )

            vm.setPicker(EntryPicker.Account)

            assertEquals(listOf("w", "w2"), vm.uiState.value.pickableAccounts.map { it.id }.sorted())
        }

    @Test
    fun `GIVEN a series WHEN the domain refuses the currency THEN the error has its own message and focus`() =
        runTest {
            seriesRepository.apply(
                SeriesWrite(
                    series = dollarSeries().copy(currency = "BRL"),
                    upserts = listOf(dollarOccurrence()),
                    at = TEST_NOW,
                ),
            )
            val vm = viewModel(
                TransactionEditNavKey(transactionId = "m1", seriesScope = SeriesEditScope.THIS_AND_NEXT),
            )
            vm.chooseOrigin("w2")

            vm.save()

            val state = vm.uiState.value
            assertEquals(SaveIssue.Mismatch, state.saveIssue)
            assertFalse(state.saveFailed)
            assertEquals(EntryField.Generic, state.errorFocus?.field)
            vm.type("1")
            assertNull(vm.uiState.value.saveIssue)
        }

    @Test
    fun `GIVEN a transfer between currencies THEN the keypad edits only the targeted amount`() {
        val vm = transferToDollars()
        vm.type("54000")
        assertTrue(vm.uiState.value.crossCurrency)
        assertFalse(vm.uiState.value.counterAmountActive)

        vm.setCounterAmountTargeted(true)
        vm.type("1000")
        assertTrue(vm.uiState.value.counterAmountActive)
        assertEquals(1000L, vm.uiState.value.form.counterAmount.magnitudeCents)
        assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)

        vm.setCounterAmountTargeted(false)
        vm.type("0")
        assertEquals(540_000L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals(1000L, vm.uiState.value.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN the second amount is missing THEN saving shows its error`() {
        val vm = transferToDollars()
        vm.type("54000")

        vm.save()

        val state = vm.uiState.value
        assertTrue(state.counterAmountError)
        assertEquals(EntryField.CounterAmount, state.errorFocus?.field)
        assertTrue(state.counterAmountActive)
        assertFalse(state.amountError)
        assertTrue(transactions.stored.isEmpty())
        vm.type("1")
        assertFalse(vm.uiState.value.counterAmountError)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN both amounts are typed THEN both are saved and undo removes them`() =
        runTest {
            val vm = transferToDollars()
            vm.type("54000")
            vm.setCounterAmountTargeted(true)
            vm.type("10000")

            vm.save()

            val saved = transactions.stored.single()
            assertEquals(-54_000L, saved.amountCents)
            assertEquals(10_000L, saved.counterAmountCents)
            assertEquals("BRL", saved.currency)
            messenger.shown.single().undo!!.invoke()
            assertTrue(transactions.stored.isEmpty())
        }

    @Test
    fun `GIVEN a transfer between currencies WHEN previewing THEN the destination uses the second amount`() {
        val vm = transferToDollars()
        vm.type("54000")
        assertFalse(requireNotNull(vm.uiState.value.transferView).complete)

        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        val view = requireNotNull(vm.uiState.value.transferView)
        assertTrue(view.complete)
        assertEquals(46_000L, view.from.balanceAfterCents)
        assertEquals(10_000L, view.to.balanceAfterCents)
    }

    @Test
    fun `GIVEN a second amount WHEN the destination returns to the same currency THEN it is cleared`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.chooseDestination("b")

        val state = vm.uiState.value
        assertFalse(state.crossCurrency)
        assertEquals(0L, state.form.counterAmount.magnitudeCents)
        assertFalse(state.counterTargeted)
        vm.chooseDestination("w")
        assertEquals(0L, vm.uiState.value.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN a second amount WHEN the type changes THEN it is cleared`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.setType(TransactionType.EXPENSE)
        vm.setType(TransactionType.TRANSFER)

        assertEquals(0L, vm.uiState.value.form.counterAmount.magnitudeCents)
        assertFalse(vm.uiState.value.counterTargeted)
    }

    @Test
    fun `GIVEN both amounts WHEN the keypad closes and reopens THEN both stay and typing goes on from them`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("1000")

        vm.setKeypadVisible(false)

        assertFalse(vm.uiState.value.keypadVisible)
        assertFalse(vm.uiState.value.counterTargeted)
        assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals(1000L, vm.uiState.value.form.counterAmount.magnitudeCents)

        vm.setKeypadVisible(true)

        assertTrue(vm.uiState.value.keypadVisible)
        assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals(1000L, vm.uiState.value.form.counterAmount.magnitudeCents)
        vm.type("0")
        assertEquals(540_000L, vm.uiState.value.form.amount.magnitudeCents)
        vm.setCounterAmountTargeted(true)
        vm.type("0")
        assertEquals(10_000L, vm.uiState.value.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN both amounts WHEN the accounts are swapped THEN the amounts go with them`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.swapAccounts()

        val form = vm.uiState.value.form
        assertEquals("w", form.accountId)
        assertEquals(10_000L, form.amount.magnitudeCents)
        assertEquals(54_000L, form.counterAmount.magnitudeCents)
        assertNull(vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN a stored transfer between currencies WHEN edited THEN the second amount is kept and saved`() = runTest {
        transactions.upsert(storedCrossTransfer())
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))

        val form = vm.uiState.value.form
        assertEquals(10_000L, form.counterAmount.magnitudeCents)
        assertTrue(form.counterAmount.prefilled)
        assertFalse(vm.uiState.value.dirty)
        vm.setDescription("novo")
        vm.save()

        assertEquals(10_000L, transactions.get("t1")!!.counterAmountCents)
        assertEquals(-54_000L, transactions.get("t1")!!.amountCents)
    }

    @Test
    fun `GIVEN a duplicate of a transfer between currencies WHEN saved THEN the copy keeps the second amount`() =
        runTest {
            transactions.upsert(storedCrossTransfer())
            val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))

            vm.save()

            val copy = transactions.stored.single { it.id != "t1" }
            assertEquals(10_000L, copy.counterAmountCents)
            assertEquals(-54_000L, copy.amountCents)
        }

    @Test
    fun `GIVEN an edited transfer between currencies WHEN undone THEN the stored second amount returns`() = runTest {
        transactions.upsert(storedCrossTransfer())
        val vm = viewModel(TransactionEditNavKey(transactionId = "t1"))
        vm.setCounterAmountTargeted(true)
        vm.type("20000")

        vm.save()
        assertEquals(20_000L, transactions.get("t1")!!.counterAmountCents)
        messenger.shown.single().undo!!.invoke()

        assertEquals(10_000L, transactions.get("t1")!!.counterAmountCents)
        assertEquals(-54_000L, transactions.get("t1")!!.amountCents)
    }

    @Test
    fun `GIVEN a stored transfer WHEN its accounts are not in different currencies THEN no second amount is carried`() =
        runTest {
            transactions.upsert(
                testTransaction(
                    "t2",
                    categoryId = null,
                    type = TransactionType.TRANSFER,
                    counterAccountId = "b",
                ),
            )

            val state = viewModel(TransactionEditNavKey(transactionId = "t2")).uiState.value

            assertFalse(state.crossCurrency)
            assertEquals(0L, state.form.counterAmount.magnitudeCents)
        }

    @Test
    fun `GIVEN a dollar account WHEN a text is applied THEN the amount stays in the account currency`() {
        val vm = viewModel()
        vm.chooseOrigin("w")

        vm.setDescription("gastei 25")
        vm.applyQuickEntry()

        assertEquals(2500L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals("USD", vm.uiState.value.currency)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN a text is applied THEN the second amount is still asked`() {
        val vm = transferToDollars()

        vm.setDescription("transferi 300")
        vm.applyQuickEntry()
        vm.save()

        val state = vm.uiState.value
        assertEquals(30_000L, state.form.amount.magnitudeCents)
        assertEquals(0L, state.form.counterAmount.magnitudeCents)
        assertTrue(state.counterAmountError)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN both amounts WHEN the origin picker chooses the destination THEN the amounts go along`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.chooseOrigin("w")

        val state = vm.uiState.value
        assertEquals("w", state.form.accountId)
        assertEquals("a", state.form.counterAccountId)
        assertEquals(10_000L, state.form.amount.magnitudeCents)
        assertEquals(54_000L, state.form.counterAmount.magnitudeCents)
        assertFalse(state.counterTargeted)
        assertNull(state.currencyNotice)
    }

    @Test
    fun `GIVEN both amounts WHEN the destination picker chooses the origin THEN the amounts go along`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.chooseDestination("a")

        val state = vm.uiState.value
        assertEquals("w", state.form.accountId)
        assertEquals("a", state.form.counterAccountId)
        assertEquals(10_000L, state.form.amount.magnitudeCents)
        assertEquals(54_000L, state.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN a second amount WHEN the destination changes to another currency THEN the second amount is cleared`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.chooseDestination("e")

        assertTrue(vm.uiState.value.crossCurrency)
        assertEquals(0L, vm.uiState.value.form.counterAmount.magnitudeCents)
        assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a second amount WHEN the destination keeps its currency THEN the second amount stays`() {
        val vm = transferToDollars()
        vm.type("54000")
        vm.setCounterAmountTargeted(true)
        vm.type("10000")

        vm.chooseDestination("w2")

        assertEquals(10_000L, vm.uiState.value.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN a notice from the origin WHEN the destination is chosen THEN the notice stays`() {
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)
        vm.chooseDestination("b")
        vm.type("1000")
        vm.chooseOrigin("w")
        assertEquals("USD", vm.uiState.value.currencyNotice)

        vm.chooseDestination("w2")
        assertEquals("USD", vm.uiState.value.currencyNotice)
        vm.chooseOrigin("w")
        assertEquals("USD", vm.uiState.value.currencyNotice)

        vm.chooseOrigin("e")
        assertEquals("EUR", vm.uiState.value.currencyNotice)

        vm.chooseOrigin("a")
        assertNull(vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN a typed amount WHEN the type changes THEN the currency notice stays`() {
        val vm = viewModel()
        vm.type("1000")
        vm.chooseOrigin("w")

        vm.setType(TransactionType.INCOME)

        assertEquals("USD", vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN a text with a dollar account WHEN applied over a typed amount THEN the notice shows`() {
        val vm = viewModel()
        vm.type("10000")

        vm.setDescription("mercado wise")
        vm.applyQuickEntry()

        assertEquals("w", vm.uiState.value.form.accountId)
        assertEquals(10_000L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals("USD", vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN a text with an amount and a dollar account WHEN applied THEN there is no notice`() {
        val vm = viewModel()

        vm.setDescription("mercado 50 wise")
        vm.applyQuickEntry()

        assertEquals("w", vm.uiState.value.form.accountId)
        assertEquals(5000L, vm.uiState.value.form.amount.magnitudeCents)
        assertNull(vm.uiState.value.currencyNotice)
    }

    @Test
    fun `GIVEN an expense on an archived account WHEN duplicated into a foreign account THEN the amount is cleared`() =
        runTest {
            transactions.upsert(testTransaction("t1", accountId = "a", amountCents = -5000L))
            accounts.upsert(testAccount("a", "Alfa", archived = true))
            accounts.upsert(testAccount("b", archived = true))

            val state = viewModel(TransactionEditNavKey(duplicateOfId = "t1")).uiState.value

            assertEquals("e", state.form.accountId)
            assertEquals(0L, state.form.amount.magnitudeCents)
        }

    @Test
    fun `GIVEN a duplicate WHEN the account keeps its currency THEN the amount is kept`() = runTest {
        transactions.upsert(testTransaction("t1", accountId = "a", amountCents = -5000L))
        accounts.upsert(testAccount("a", "Alfa", archived = true))

        val state = viewModel(TransactionEditNavKey(duplicateOfId = "t1")).uiState.value

        assertEquals("b", state.form.accountId)
        assertEquals(5000L, state.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a transfer from an archived account WHEN duplicated THEN the origin opens empty and the destination stays`() =
        runTest {
            transactions.upsert(storedCrossTransfer())
            accounts.upsert(testAccount("a", "Alfa", archived = true))

            val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
            val state = vm.uiState.value

            assertNull(state.form.accountId)
            assertEquals("w", state.form.counterAccountId)
            assertEquals(54_000L, state.form.amount.magnitudeCents)
            assertEquals(10_000L, state.form.counterAmount.magnitudeCents)

            vm.chooseOrigin("b")

            assertEquals("b", vm.uiState.value.form.accountId)
            assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
            assertEquals(10_000L, vm.uiState.value.form.counterAmount.magnitudeCents)
        }

    @Test
    fun `GIVEN a transfer to an archived account WHEN duplicated THEN the destination opens empty and the origin stays`() =
        runTest {
            transactions.upsert(storedCrossTransfer())
            accounts.upsert(testAccount("w", "Wise", currency = "USD", archived = true))

            val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
            val state = vm.uiState.value

            assertEquals("a", state.form.accountId)
            assertNull(state.form.counterAccountId)
            assertEquals(54_000L, state.form.amount.magnitudeCents)
            assertEquals(10_000L, state.form.counterAmount.magnitudeCents)

            vm.chooseDestination("w2")

            assertEquals("w2", vm.uiState.value.form.counterAccountId)
            assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
            assertEquals(10_000L, vm.uiState.value.form.counterAmount.magnitudeCents)
        }

    @Test
    fun `GIVEN a transfer with both accounts archived WHEN duplicated THEN both sides open empty`() = runTest {
        transactions.upsert(storedCrossTransfer())
        accounts.upsert(testAccount("a", "Alfa", archived = true))
        accounts.upsert(testAccount("w", "Wise", currency = "USD", archived = true))

        val state = viewModel(TransactionEditNavKey(duplicateOfId = "t1")).uiState.value

        assertNull(state.form.accountId)
        assertNull(state.form.counterAccountId)
        assertEquals(54_000L, state.form.amount.magnitudeCents)
        assertEquals(10_000L, state.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN an archived origin WHEN another currency is chosen THEN both amounts clear`() = runTest {
        transactions.upsert(storedCrossTransfer())
        accounts.upsert(testAccount("a", "Alfa", archived = true))

        val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
        vm.chooseOrigin("e")

        assertEquals("e", vm.uiState.value.form.accountId)
        assertEquals("w", vm.uiState.value.form.counterAccountId)
        assertEquals(0L, vm.uiState.value.form.amount.magnitudeCents)
        assertEquals(0L, vm.uiState.value.form.counterAmount.magnitudeCents)
    }

    @Test
    fun `GIVEN an archived destination WHEN another currency is chosen THEN only the second amount clears`() =
        runTest {
            transactions.upsert(storedCrossTransfer())
            accounts.upsert(testAccount("w", "Wise", currency = "USD", archived = true))

            val vm = viewModel(TransactionEditNavKey(duplicateOfId = "t1"))
            vm.chooseDestination("e")

            assertEquals("e", vm.uiState.value.form.counterAccountId)
            assertEquals(54_000L, vm.uiState.value.form.amount.magnitudeCents)
            assertEquals(0L, vm.uiState.value.form.counterAmount.magnitudeCents)
        }

    private fun dollarSeries() = TransactionSeries(
        id = "s", kind = SeriesKind.MONTHLY, accountId = "w", categoryId = "food", amountCents = -10_000L,
        description = "mercado", startDate = LocalDate(2026, 1, 31), dayOfMonth = 31,
        currency = "USD", createdAt = TEST_NOW, updatedAt = TEST_NOW,
    )

    private fun dollarOccurrence() = testTransaction(
        "m1", accountId = "w", amountCents = -10_000L, date = LocalDate(2026, 1, 31), settled = false,
        seriesId = "s", currency = "USD",
    ).copy(occurrenceMonth = YearMonth(2026, 1))
}
