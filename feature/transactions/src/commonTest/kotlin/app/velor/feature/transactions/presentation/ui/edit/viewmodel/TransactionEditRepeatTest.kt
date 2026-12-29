package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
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
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase

class TransactionEditRepeatTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(testAccount("a", "Alfa"), testAccount("b", "Beta"), testAccount("c", "Gama")),
    )
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("home"), testCategory("pay", CategoryFlow.INCOME)),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val ids = SequentialIdGenerator()
    private val oldDay = LocalDate(2026, 5, 2)

    private fun viewModel() = TransactionEditViewModel(
        key = TransactionEditNavKey(),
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
            seriesRepository, transactions, accounts, categories, clock, SequentialIdGenerator(),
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
        savedState = SavedStateHandle(),
    )

    private val TransactionEditViewModel.form get() = uiState.value.form

    private val TransactionEditViewModel.repeats get() = uiState.value.quick.repeats

    private fun TransactionEditViewModel.type(digits: String) =
        digits.forEach { typeKey("$it") }

    private fun TransactionEditViewModel.tapFirstRepeat() = applyRepeat(repeats.first())

    private suspend fun storeMarket(
        accountId: String = "b",
        amountCents: Long = -5_000L,
    ) = transactions.upsert(
        testTransaction("t1", accountId = accountId, amountCents = amountCents, date = oldDay)
            .copy(description = "mercado zona"),
    )

    @Test
    fun `GIVEN a past entry WHEN typing part of its description THEN a card shows and a number hides it`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.setDescription("merc")
        assertEquals(listOf("mercado zona"), vm.repeats.map { it.description })

        vm.setDescription("merc 50")
        assertTrue(vm.repeats.isEmpty())

        vm.setDescription("merc")
        assertEquals(1, vm.repeats.size)
    }

    @Test
    fun `GIVEN one letter or an empty text WHEN typing THEN no card shows`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.setDescription("m")
        assertTrue(vm.repeats.isEmpty())

        vm.setDescription("")
        assertTrue(vm.repeats.isEmpty())
    }

    @Test
    fun `GIVEN a card WHEN tapping it THEN type category account and description are filled but nothing is saved`() =
        runTest {
            storeMarket()
            val vm = viewModel()
            vm.setPicker(EntryPicker.Account)
            vm.selectAccount("a")
            val dateBefore = vm.form.date
            vm.setDescription("merc")

            vm.tapFirstRepeat()

            assertEquals(TransactionType.EXPENSE, vm.form.type)
            assertEquals("b", vm.form.accountId)
            assertEquals("food", vm.form.expenseCategoryId)
            assertEquals("Mercado zona", vm.form.description)
            assertEquals(5_000L, vm.form.amount.magnitudeCents)
            assertEquals(dateBefore, vm.form.date)
            assertFalse(vm.uiState.value.formStatus.saved)
            assertFalse(vm.uiState.value.saving)
            assertEquals(1, transactions.getByAccount("b").size)
        }

    @Test
    fun `GIVEN an amount already typed WHEN tapping a card THEN the typed amount stays`() = runTest {
        storeMarket()
        val vm = viewModel()
        vm.type("1234")
        vm.setDescription("merc")

        vm.tapFirstRepeat()

        assertEquals(1_234L, vm.form.amount.magnitudeCents)
        assertEquals("b", vm.form.accountId)
    }

    @Test
    fun `GIVEN a transfer card WHEN tapping it THEN the transfer is filled with both accounts`() = runTest {
        transactions.upsert(
            testTransaction(
                "t1",
                accountId = "a",
                categoryId = null,
                amountCents = -20_000L,
                type = TransactionType.TRANSFER,
                counterAccountId = "b",
                date = oldDay,
            ).copy(description = "reserva"),
        )
        val vm = viewModel()
        vm.setDescription("reser")

        vm.tapFirstRepeat()

        assertEquals(TransactionType.TRANSFER, vm.form.type)
        assertEquals("a", vm.form.accountId)
        assertEquals("b", vm.form.counterAccountId)
        assertEquals(20_000L, vm.form.amount.magnitudeCents)
        assertEquals("Reserva", vm.form.description)
    }

    @Test
    fun `GIVEN an income card WHEN tapping it THEN the income category is filled`() = runTest {
        transactions.upsert(
            testTransaction(
                "t1",
                accountId = "a",
                categoryId = "pay",
                amountCents = 30_000L,
                type = TransactionType.INCOME,
                date = oldDay,
            ).copy(description = "freela"),
        )
        val vm = viewModel()
        vm.setDescription("free")

        vm.tapFirstRepeat()

        assertEquals(TransactionType.INCOME, vm.form.type)
        assertEquals("pay", vm.form.incomeCategoryId)
        assertEquals(30_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN an installment of a series WHEN tapping its card THEN the entry is a single one`() = runTest {
        transactions.upsert(
            testTransaction("t1", accountId = "a", amountCents = -9_000L, date = oldDay)
                .copy(description = "geladeira", seriesId = "s1", occurrenceMonth = null, installmentNumber = 2),
        )
        val vm = viewModel()
        vm.setDescription("gela")

        vm.tapFirstRepeat()

        assertEquals(EntryRepeat.None, vm.form.repeat)
        assertEquals(DEFAULT_INSTALLMENT_COUNT, vm.form.installmentCount)
        assertEquals(EntryForm().dayOfMonth, vm.form.dayOfMonth)
        assertNull(vm.uiState.value.series)
        assertEquals(9_000L, vm.form.amount.magnitudeCents)
    }

    @Test
    fun `GIVEN a tapped card WHEN the description is edited again THEN the cards come back`() = runTest {
        storeMarket()
        val vm = viewModel()
        vm.setDescription("merc")

        vm.tapFirstRepeat()

        assertTrue(vm.repeats.isEmpty())
        vm.setDescription("Mercado zon")
        assertEquals(1, vm.repeats.size)
    }

    private val TransactionEditViewModel.suggestions get() = uiState.value.repeatSuggestions

    private fun TransactionEditViewModel.fillLikeMarket(
        accountId: String = "b",
        categoryId: String = "food",
        digits: String = "5000",
        description: String = "Mercado zona",
    ) {
        selectAccount(accountId)
        selectCategory(categoryId, fromTile = true)
        type(digits)
        setDescription(description)
    }

    private suspend fun storeReserve() = transactions.upsert(
        testTransaction(
            "t1",
            accountId = "a",
            categoryId = null,
            amountCents = -20_000L,
            type = TransactionType.TRANSFER,
            counterAccountId = "b",
            date = oldDay,
        ).copy(description = "reserva"),
    )

    @Test
    fun `GIVEN a form equal to a past entry WHEN its description is typed THEN no past card shows`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.fillLikeMarket()

        assertEquals(1, vm.repeats.size)
        assertTrue(vm.suggestions.isEmpty())
        vm.setDescription("Mercado zona ")
        assertEquals(1, vm.repeats.size)
        assertTrue(vm.suggestions.isEmpty())
    }

    @Test
    fun `GIVEN a form with another account WHEN the description is typed THEN the past card shows`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.fillLikeMarket(accountId = "a")

        assertEquals(1, vm.suggestions.size)
    }

    @Test
    fun `GIVEN a form with another category WHEN the description is typed THEN the past card shows`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.fillLikeMarket(categoryId = "home")

        assertEquals(1, vm.suggestions.size)
    }

    @Test
    fun `GIVEN a form without amount WHEN the description is typed THEN the past card shows`() = runTest {
        storeMarket()
        val vm = viewModel()

        vm.fillLikeMarket(digits = "")

        assertEquals(1, vm.suggestions.size)
    }

    @Test
    fun `GIVEN a transfer equal to a past one WHEN only the destination differs THEN the past card shows`() = runTest {
        storeReserve()
        val vm = viewModel()
        vm.setType(TransactionType.TRANSFER)
        vm.selectAccount("a")
        vm.setPicker(EntryPicker.To)
        vm.selectAccount("b")
        vm.type("20000")

        vm.setDescription("Reserva")

        assertEquals(1, vm.repeats.size)
        assertTrue(vm.suggestions.isEmpty())
        vm.setPicker(EntryPicker.To)
        vm.selectAccount("c")
        assertEquals("c", vm.form.counterAccountId)
        assertEquals(1, vm.suggestions.size)
    }

    @Test
    fun `GIVEN a tapped card WHEN the description changes and returns THEN the card shows only while it differs`() =
        runTest {
            storeMarket()
            val vm = viewModel()
            vm.setDescription("merc")

            vm.tapFirstRepeat()

            assertTrue(vm.suggestions.isEmpty())
            vm.setDescription("Mercado zon")
            assertEquals(1, vm.suggestions.size)
            vm.setDescription("Mercado zona")
            assertTrue(vm.suggestions.isEmpty())
        }
}
