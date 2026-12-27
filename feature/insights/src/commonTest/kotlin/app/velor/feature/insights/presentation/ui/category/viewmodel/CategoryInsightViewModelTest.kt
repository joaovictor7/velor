package app.velor.feature.insights.presentation.ui.category.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.TEST_NOW
import app.velor.feature.insights.TEST_TODAY
import app.velor.feature.insights.analytic.screen.CategoryInsightScreenAnalytic
import app.velor.feature.insights.testAccount
import app.velor.feature.insights.testCategory
import app.velor.feature.insights.testExpense
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoryInsightViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val other = Category(
        "other", "Outros", "OU", app.velor.core.domain.finance.model.CategoryFlow.EXPENSE,
        DefaultCategory.OTHER_EXPENSE.key, TEST_NOW, TEST_NOW,
    )
    private val categories = FakeCategoryRepository(listOf(testCategory("food"), other))
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()

    private fun viewModel(
        key: CategoryInsightNavKey,
        categoryRepository: CategoryRepository = categories,
    ) = CategoryInsightViewModel(
        key = key,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        categories = categoryRepository,
        series = FakeTransactionSeriesRepository(),
        institutionRepository = FakeInstitutionRepository(),
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, CategoryInsightScreenAnalytic),
    )

    private suspend fun givenData() {
        accounts.upsert(testAccount("a"))
        transactions.upsert(testExpense("jun-1", 6_000L, "food", LocalDate(2026, 6, 10)))
        transactions.upsert(testExpense("jun-2", 3_000L, "food", LocalDate(2026, 6, 12)))
        transactions.upsert(testExpense("jun-other", 1_000L, "gone", LocalDate(2026, 6, 11)))
        transactions.upsert(testExpense("may", 12_000L, "food", LocalDate(2026, 5, 3)))
    }

    @Test
    fun `GIVEN the entry animation was shown WHEN data changes THEN it does not animate again`() = runTest {
        givenData()
        val viewModel = viewModel(CategoryInsightNavKey("food"))
        assertTrue(viewModel.uiState.value.animateEntry)

        viewModel.entryAnimationShown()
        transactions.upsert(testExpense("jun-3", 1_000L, "food", LocalDate(2026, 6, 13)))

        assertEquals(10_000L, viewModel.uiState.value.cents)
        assertFalse(viewModel.uiState.value.animateEntry)
    }

    @Test
    fun `GIVEN a category WHEN created THEN it has the month total share bars average and entries`() = runTest {
        givenData()

        val state = viewModel(CategoryInsightNavKey("food")).uiState.value

        assertEquals(CategoryInsightStatus.Ready, state.status)
        assertEquals(9_000L, state.cents)
        assertEquals(90, state.percent)
        assertEquals(6, state.months.size)
        assertEquals(12_000L, state.averageCents)
        assertEquals(1f, state.averageFraction)
        assertEquals(listOf("jun-2", "jun-1"), state.entries.map { it.id })
        assertTrue(state.monthIsOpen)
        assertTrue(state.editable)
    }

    @Test
    fun `GIVEN a deleted category WHEN opening Outros THEN its spending is there and it cannot be edited`() = runTest {
        givenData()

        val state = viewModel(CategoryInsightNavKey("other")).uiState.value

        assertEquals(1_000L, state.cents)
        assertFalse(state.editable)
    }

    @Test
    fun `GIVEN accounts picked WHEN opening THEN only their entries count`() = runTest {
        givenData()
        accounts.upsert(testAccount("b"))
        transactions.upsert(testExpense("other-account", 5_000L, "food", accountId = "b"))

        val state = viewModel(CategoryInsightNavKey("food", accountIds = listOf("b"))).uiState.value

        assertEquals(5_000L, state.cents)
    }

    @Test
    fun `GIVEN an unknown category WHEN created THEN it is not found`() = runTest {
        givenData()

        assertEquals(
            CategoryInsightStatus.NotFound,
            viewModel(CategoryInsightNavKey("missing")).uiState.value.status,
        )
    }

    @Test
    fun `GIVEN the screen WHEN editing and opening an entry THEN it navigates to the existing screens`() = runTest {
        givenData()
        val viewModel = viewModel(CategoryInsightNavKey("food"))

        viewModel.uiEvent.test {
            viewModel.edit()
            assertEquals(
                CategoryEditNavKey(categoryId = "food"),
                (awaitItem() as CategoryInsightUiEvent.NavigateTo).navigationModel.navKey,
            )
            viewModel.openEntry("jun-1")
            assertEquals(
                TransactionDetailNavKey("jun-1"),
                (awaitItem() as CategoryInsightUiEvent.NavigateTo).navigationModel.navKey,
            )
        }
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN created THEN the total is in the main currency and others are noted`() =
        runTest {
            givenData()
            accounts.upsert(testAccount("usd", currency = "USD"))
            transactions.upsert(testExpense("dollars", 50_000L, "food", LocalDate(2026, 6, 13), accountId = "usd"))

            val state = viewModel(CategoryInsightNavKey("food")).uiState.value

            assertEquals(9_000L, state.cents)
            assertEquals("BRL", state.currencyCode)
            assertTrue(state.hasOtherCurrencies)
            assertTrue(state.entries.all { it.currencyCode == "BRL" })
        }

    @Test
    fun `GIVEN a foreign account without entries in the period WHEN created THEN there is no note`() = runTest {
        givenData()
        accounts.upsert(testAccount("usd", currency = "USD"))

        assertFalse(viewModel(CategoryInsightNavKey("food")).uiState.value.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a filter with an account of another currency WHEN created THEN that account is ignored`() = runTest {
        givenData()
        accounts.upsert(testAccount("usd", currency = "USD"))

        val state = viewModel(CategoryInsightNavKey("food", accountIds = listOf("usd"))).uiState.value

        assertEquals(9_000L, state.cents)
        assertTrue(state.accountLabels.isEmpty())
    }

    @Test
    fun `GIVEN pending included and a period up to today WHEN created THEN it shows up to the end of the month`() =
        runTest {
            givenData()
            transactions.upsert(testExpense("bill", 4_000L, "food", LocalDate(2026, 6, 25), settled = false))

            val state = viewModel(CategoryInsightNavKey("food", includePending = true)).uiState.value

            assertEquals(LocalDate(2026, 6, 30), state.shownEnd)
            assertEquals(13_000L, state.cents)
            assertEquals(listOf("bill", "jun-2", "jun-1"), state.entries.map { it.id })
        }

    @Test
    fun `GIVEN pending not included or a closed period WHEN created THEN the end of the period is shown`() = runTest {
        givenData()

        assertEquals(TEST_TODAY, viewModel(CategoryInsightNavKey("food")).uiState.value.shownEnd)

        val closed = CategoryInsightNavKey(
            "food",
            start = "2026-05-01",
            end = "2026-05-31",
            includePending = true,
        )
        assertEquals(LocalDate(2026, 5, 31), viewModel(closed).uiState.value.shownEnd)
    }

    private fun whole(start: LocalDate, end: LocalDate) =
        CategoryInsightUiState(today = TEST_TODAY, range = DateRange(start, end)).wholeMonth

    @Test
    fun `GIVEN a closed month or the open one up to today WHEN reading the range THEN it is a whole month`() {
        assertTrue(whole(LocalDate(2026, 5, 1), LocalDate(2026, 5, 31)))
        assertTrue(whole(LocalDate(2026, 6, 1), TEST_TODAY))
    }

    @Test
    fun `GIVEN several months or partial dates WHEN reading the range THEN it is not a whole month`() {
        assertFalse(whole(LocalDate(2026, 4, 1), TEST_TODAY))
        assertFalse(whole(LocalDate(2026, 4, 1), LocalDate(2026, 5, 31)))
        assertFalse(whole(LocalDate(2026, 5, 2), LocalDate(2026, 5, 31)))
        assertFalse(whole(LocalDate(2026, 5, 1), LocalDate(2026, 5, 30)))
        assertFalse(whole(LocalDate(2026, 6, 1), LocalDate(2026, 6, 14)))
        assertFalse(CategoryInsightUiState(today = TEST_TODAY).wholeMonth)
    }


    private fun openKey(openPeriod: String?) = CategoryInsightNavKey(
        "food",
        start = "2026-06-01",
        end = TEST_TODAY.toString(),
        includePending = true,
        openPeriod = openPeriod,
    )

    private suspend fun givenPendingBills() {
        givenData()
        transactions.upsert(testExpense("bill", 4_000L, "food", LocalDate(2026, 6, 25), settled = false))
        transactions.upsert(testExpense("july", 2_000L, "food", LocalDate(2026, 7, 20), settled = false))
    }

    @Test
    fun `GIVEN an open period WHEN the day and the month turn THEN the range follows with the pending ones`() =
        runTest {
            givenPendingBills()
            val viewModel = viewModel(openKey("THIS_MONTH"))

            clock.today = LocalDate(2026, 6, 16)
            var state = viewModel.uiState.value
            assertEquals(DateRange(LocalDate(2026, 6, 1), LocalDate(2026, 6, 16)), state.range)
            assertEquals(LocalDate(2026, 6, 30), state.shownEnd)
            assertEquals(13_000L, state.cents)

            clock.today = LocalDate(2026, 7, 2)
            state = viewModel.uiState.value
            assertEquals(DateRange(LocalDate(2026, 7, 1), LocalDate(2026, 7, 2)), state.range)
            assertEquals(LocalDate(2026, 7, 31), state.shownEnd)
            assertEquals(2_000L, state.cents)
            assertEquals(listOf("july"), state.entries.map { it.id })
        }

    @Test
    fun `GIVEN a closed period WHEN the month turns THEN the range stays`() = runTest {
        givenPendingBills()
        val viewModel = viewModel(openKey(null))

        clock.today = LocalDate(2026, 7, 2)

        val state = viewModel.uiState.value
        assertEquals(DateRange(LocalDate(2026, 6, 1), TEST_TODAY), state.range)
        assertEquals(TEST_TODAY, state.shownEnd)
        assertEquals(9_000L, state.cents)
    }

    @Test
    fun `GIVEN an unknown open period WHEN created THEN the start and end of the key are used`() = runTest {
        givenData()

        val key = openKey("SOMETHING").copy(start = "2026-05-01", end = "2026-05-31")

        assertEquals(
            DateRange(LocalDate(2026, 5, 1), LocalDate(2026, 5, 31)),
            viewModel(key).uiState.value.range,
        )
    }

    @Test
    fun `GIVEN a shown category WHEN showing another key THEN the content changes`() = runTest {
        givenData()
        val viewModel = viewModel(CategoryInsightNavKey("food"))

        viewModel.show(CategoryInsightNavKey("other"))

        assertEquals(1_000L, viewModel.uiState.value.cents)
        assertEquals(listOf("jun-other"), viewModel.uiState.value.entries.map { it.id })
        assertFalse(viewModel.uiState.value.editable)
    }

    @Test
    fun `GIVEN a shown category WHEN showing an equal key THEN it is not collected again`() = runTest {
        givenData()
        var collections = 0
        val counting = object : CategoryRepository by categories {
            override fun observeAll() = categories.observeAll().onStart { collections++ }
        }
        val viewModel = viewModel(CategoryInsightNavKey("food"), counting)

        viewModel.show(CategoryInsightNavKey("food"))
        assertEquals(1, collections)

        viewModel.show(CategoryInsightNavKey("other"))
        assertEquals(2, collections)
    }

    @Test
    fun `GIVEN a not found category WHEN showing another still loading THEN nothing of the first is left`() = runTest {
        givenData()
        var collections = 0
        val stalling = object : CategoryRepository by categories {
            override fun observeAll() = if (collections++ == 0) categories.observeAll() else emptyFlow()
        }
        val viewModel = viewModel(CategoryInsightNavKey("unknown"), stalling)
        assertEquals(CategoryInsightStatus.NotFound, viewModel.uiState.value.status)
        assertEquals("unknown", viewModel.uiState.value.categoryId)

        viewModel.show(CategoryInsightNavKey("food"))

        assertEquals(CategoryInsightUiState(categoryId = "food"), viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a shown category WHEN only the accounts change THEN the content stays until the new one`() = runTest {
        givenData()
        var collections = 0
        val stalling = object : CategoryRepository by categories {
            override fun observeAll() = if (collections++ == 0) categories.observeAll() else emptyFlow()
        }
        val viewModel = viewModel(CategoryInsightNavKey("food"), stalling)

        viewModel.show(CategoryInsightNavKey("food", accountIds = listOf("a")))

        assertEquals(CategoryInsightStatus.Ready, viewModel.uiState.value.status)
        assertEquals(9_000L, viewModel.uiState.value.cents)
    }
}
