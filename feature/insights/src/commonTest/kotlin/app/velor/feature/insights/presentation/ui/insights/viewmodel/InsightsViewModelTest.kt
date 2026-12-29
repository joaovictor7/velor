package app.velor.feature.insights.presentation.ui.insights.viewmodel

import app.velor.core.domain.finance.model.Tag
import app.cash.turbine.test
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsFilter
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Variation
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.navkey.insights.CategoryInsightNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.TEST_NOW
import app.velor.feature.insights.TEST_TODAY
import app.velor.feature.insights.analytic.screen.CategoryInsightScreenAnalytic
import app.velor.feature.insights.analytic.screen.InsightsScreenAnalytic
import app.velor.feature.insights.testAccount
import app.velor.feature.insights.testCategory
import app.velor.feature.insights.testExpense
import app.velor.feature.insights.testIncome
import dev.mokkery.MockMode
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class InsightsViewModelTest : BaseTest() {

    private class FlakyAccounts(private val delegate: FakeFinancialAccountRepository) :
        FinancialAccountRepository by delegate {
        var fail = true

        override fun observeAll(): Flow<List<FinancialAccount>> =
            if (fail) flow { error("disk") } else delegate.observeAll()
    }

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("rent"), testCategory("salary", CategoryFlow.INCOME)),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()

    private fun viewModel(
        accountRepository: FinancialAccountRepository = accounts,
        principal: Flow<String> = flowOf("BRL"),
        resumeSync: Flow<Boolean> = flowOf(false),
        tags: Flow<List<Tag>> = flowOf(emptyList()),
    ) = InsightsViewModel(
        tags = tags,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accountRepository, transactions),
            clock,
            dispatcher,
            principalCurrency = principal,
            resumeSync = resumeSync,
        ),
        categories = categories,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, InsightsScreenAnalytic),
    )

    private suspend fun givenData() {
        accounts.upsert(testAccount("a"))
        accounts.upsert(testAccount("b"))
        transactions.upsert(testExpense("food-now", 30_000L, "food"))
        transactions.upsert(testExpense("rent-now", 10_000L, "rent", accountId = "b"))
        transactions.upsert(testExpense("food-before", 10_000L, "food", LocalDate(2026, 5, 10)))
    }

    @Test
    fun `GIVEN spending WHEN created THEN the ranking has percents that add up and the variation`() = runTest {
        givenData()

        val data = viewModel().uiState.value.data

        assertNotNull(data)
        assertEquals(40_000L, data.totalCents)
        assertEquals(listOf("food", "rent"), data.ranking.map { it.id })
        assertEquals(listOf(75, 25), data.ranking.map { it.percent })
        assertEquals(Variation.Change(300), data.variation)
        assertEquals("Categoria food", data.rise?.name)
    }

    @Test
    fun `GIVEN a previous period WHEN created THEN the bars are shares of the total and a new category is marked new`() =
        runTest {
            givenData()

            val data = viewModel().uiState.value.data

            assertNotNull(data)
            assertTrue(data.hasPrevious)
            assertEquals(listOf(0.75f, 0.25f), data.ranking.map { it.fraction })
            assertEquals(listOf(0.25f, 0f), data.ranking.map { it.previousFraction })
            assertEquals(Variation.New, data.ranking.last().variation)
            assertEquals(0L, data.afterTodayCents)
        }

    @Test
    fun `GIVEN no spending in the previous period WHEN created THEN there is nothing to compare and no ticks`() =
        runTest {
            accounts.upsert(testAccount("a"))
            transactions.upsert(testExpense("food-now", 30_000L, "food"))
            transactions.upsert(testExpense("rent-now", 10_000L, "rent"))

            val data = viewModel().uiState.value.data

            assertNotNull(data)
            assertFalse(data.hasPrevious)
            assertEquals(0L, data.previousTotalCents)
            assertEquals(listOf(0.75f, 0.25f), data.ranking.map { it.fraction })
            assertTrue(data.ranking.all { it.previousFraction == null })
            assertEquals(DateRange(LocalDate(2026, 5, 1), LocalDate(2026, 5, 15)), data.previousRange)
        }

    @Test
    fun `GIVEN an entry paid with a date after today WHEN created THEN the total counts it and the amount is kept apart`() =
        runTest {
            givenData()
            transactions.upsert(testExpense("later", 16_500L, "rent", LocalDate(2026, 6, 20)))

            val data = viewModel().uiState.value.data

            assertNotNull(data)
            assertEquals(56_500L, data.totalCents)
            assertEquals(16_500L, data.afterTodayCents)
            assertEquals(Variation.Change(300), data.variation)
        }

    @Test
    fun `GIVEN no entries at all WHEN created THEN it is empty without data`() = runTest {
        accounts.upsert(testAccount("a"))

        assertEquals(InsightsEmpty.NoData, viewModel().uiState.value.data?.empty)
    }

    @Test
    fun `GIVEN only income WHEN created THEN it tells there is only income`() = runTest {
        accounts.upsert(testAccount("a"))
        transactions.upsert(testIncome("pay", 50_000L))

        assertEquals(InsightsEmpty.OnlyIncome, viewModel().uiState.value.data?.empty)
    }

    @Test
    fun `GIVEN spending only last month WHEN created THEN this month has no spending`() = runTest {
        accounts.upsert(testAccount("a"))
        transactions.upsert(testExpense("old", 5_000L, date = LocalDate(2026, 5, 10)))

        assertEquals(InsightsEmpty.NoSpending, viewModel().uiState.value.data?.empty)
    }

    @Test
    fun `GIVEN filters WHEN picking an account and including pending THEN the totals follow and clearing restores`() =
        runTest {
            givenData()
            transactions.upsert(testExpense("pending", 7_000L, "food", settled = false))
            val viewModel = viewModel()
            assertEquals(40_000L, viewModel.uiState.value.data?.totalCents)

            viewModel.setIncludePending(true)
            assertEquals(47_000L, viewModel.uiState.value.data?.totalCents)
            viewModel.toggleAccount("b")
            assertEquals(10_000L, viewModel.uiState.value.data?.totalCents)
            assertEquals(2, viewModel.uiState.value.activeFilterCount)

            viewModel.clearFilters()
            assertEquals(40_000L, viewModel.uiState.value.data?.totalCents)
            assertEquals(0, viewModel.uiState.value.activeFilterCount)
        }

    @Test
    fun `GIVEN only the period changed WHEN switching tabs THEN the count stays at zero`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.previousMonth()

        assertEquals(YearMonth(2026, 5), viewModel.uiState.value.filter.month)
        assertEquals(0, viewModel.uiState.value.activeFilterCount)
        viewModel.selectTab(InsightsTab.Flow)
        assertEquals(0, viewModel.uiState.value.activeFilterCount)
    }

    @Test
    fun `GIVEN a period and an account and pending WHEN switching tabs THEN both count only the last two`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.previousMonth()
        viewModel.toggleAccount("b")
        viewModel.setIncludePending(true)

        assertEquals(2, viewModel.uiState.value.activeFilterCount)
        viewModel.selectTab(InsightsTab.Flow)
        assertEquals(2, viewModel.uiState.value.activeFilterCount)
    }

    @Test
    fun `GIVEN only the period changed WHEN clearing the filters THEN it goes back to this month`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.previousMonth()
        assertEquals(10_000L, viewModel.uiState.value.data?.totalCents)

        viewModel.clearFilters()

        assertEquals(InsightsFilter(), viewModel.uiState.value.filter)
        assertEquals(40_000L, viewModel.uiState.value.data?.totalCents)
    }

    @Test
    fun `GIVEN a picked account that is gone WHEN the data arrives THEN it leaves the filter and the count`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.toggleAccount("gone")

        assertEquals(emptySet(), viewModel.uiState.value.filter.accountIds)
        assertEquals(0, viewModel.uiState.value.activeFilterCount)
    }

    @Test
    fun `GIVEN a custom period WHEN picking dates THEN the range is clamped to today and ordered`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.selectPeriod(InsightsPeriod.CUSTOM)
        viewModel.setCustomRange(LocalDate(2026, 6, 20), LocalDate(2026, 6, 30))

        val range = viewModel.uiState.value.filter.customRange
        assertEquals(TEST_TODAY, range?.start)
        assertEquals(TEST_TODAY, range?.end)
    }

    @Test
    fun `GIVEN a custom period WHEN the new start is after the old end THEN both ends apply at once`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.selectPeriod(InsightsPeriod.CUSTOM)
        viewModel.setCustomRange(LocalDate(2026, 3, 1), LocalDate(2026, 3, 10))

        viewModel.setCustomRange(LocalDate(2026, 5, 5), LocalDate(2026, 5, 20))

        assertEquals(
            DateRange(LocalDate(2026, 5, 5), LocalDate(2026, 5, 20)),
            viewModel.uiState.value.filter.customRange,
        )
    }

    @Test
    fun `GIVEN a tapped category WHEN opening it THEN the key carries the period and the filters`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.toggleAccount("a")
        viewModel.setIncludePending(true)

        viewModel.uiEvent.test {
            viewModel.openCategory("food")
            val key = (awaitItem() as InsightsUiEvent.NavigateTo).navigationModel.navKey
            assertEquals(
                CategoryInsightNavKey("food", "2026-06-01", TEST_TODAY.toString(), listOf("a"), true, "MONTH"),
                key,
            )
        }
    }

    @Test
    fun `GIVEN the flow tab WHEN there is income and expense THEN six months come with the leftover`() = runTest {
        givenData()
        transactions.upsert(testIncome("pay", 100_000L))
        val viewModel = viewModel()

        viewModel.selectTab(InsightsTab.Flow)

        val flow = viewModel.uiState.value.data?.flow.orEmpty()
        assertEquals(6, flow.size)
        assertEquals(60_000L, flow.last().leftoverCents)
        assertEquals(-10_000L, flow[4].leftoverCents)
    }

    @Test
    fun `GIVEN the flow tab WHEN opening a month THEN the categories show that whole month`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.selectTab(InsightsTab.Flow)

        viewModel.openMonth(YearMonth(2026, 5))

        val state = viewModel.uiState.value
        assertEquals(InsightsTab.Categories, state.tab)
        assertEquals(DateRange(LocalDate(2026, 5, 1), LocalDate(2026, 5, 31)), state.data?.range)
        assertEquals(10_000L, state.data?.totalCents)
    }

    @Test
    fun `GIVEN the current month WHEN moving back and forward THEN it never goes past the current one`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.previousMonth()
        assertEquals(YearMonth(2026, 5), viewModel.uiState.value.filter.month)

        viewModel.nextMonth()
        viewModel.nextMonth()
        assertNull(viewModel.uiState.value.filter.month)
        assertEquals(40_000L, viewModel.uiState.value.data?.totalCents)
    }

    @Test
    fun `GIVEN a chosen month WHEN another period comes and goes THEN the month is still the chosen one`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.openMonth(YearMonth(2026, 5))

        viewModel.selectPeriod(InsightsPeriod.THIS_YEAR)
        assertEquals(50_000L, viewModel.uiState.value.data?.totalCents)

        viewModel.selectPeriod(InsightsPeriod.MONTH)
        assertEquals(10_000L, viewModel.uiState.value.data?.totalCents)
    }

    @Test
    fun `GIVEN the data fails to load WHEN retrying THEN it shows the error and then recovers`() = runTest {
        accounts.upsert(testAccount("a"))
        val flaky = FlakyAccounts(accounts)
        val viewModel = viewModel(flaky)
        assertEquals(InsightsStatus.Error, viewModel.uiState.value.status)

        flaky.fail = false
        viewModel.retry()

        assertEquals(InsightsStatus.Ready, viewModel.uiState.value.status)
        assertTrue(viewModel.uiState.value.data != null)
    }

    @Test
    fun `GIVEN spending in two currencies WHEN created THEN only the main one counts and the filter lists its accounts`() =
        runTest {
            givenData()
            accounts.upsert(testAccount("usd", currency = "USD"))
            transactions.upsert(testExpense("dollars", 99_000L, "food", accountId = "usd"))

            val data = viewModel().uiState.value.data

            assertNotNull(data)
            assertEquals(40_000L, data.totalCents)
            assertEquals("BRL", data.currencyCode)
            assertTrue(data.hasOtherCurrencies)
            assertEquals(listOf("a", "b"), data.accounts.map { it.id })
        }

    @Test
    fun `GIVEN only main currency accounts WHEN created THEN there is no mention of other currencies`() = runTest {
        givenData()

        val data = viewModel().uiState.value.data

        assertNotNull(data)
        assertEquals(InsightsEmpty.None, data.empty)
        assertEquals(false, data.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN only accounts in other currencies WHEN created THEN the empty state says so`() = runTest {
        accounts.upsert(testAccount("usd", currency = "USD"))
        transactions.upsert(testExpense("dollars", 5_000L, "food", accountId = "usd"))

        val data = viewModel().uiState.value.data

        assertEquals(InsightsEmpty.OnlyOtherCurrencies, data?.empty)
        assertTrue(data?.accounts.orEmpty().isEmpty())
    }

    @Test
    fun `GIVEN the only main currency account left out of the total WHEN created THEN it is not the other currencies state`() =
        runTest {
            accounts.upsert(testAccount("off", includeInTotal = false))
            accounts.upsert(testAccount("usd", currency = "USD"))
            transactions.upsert(testExpense("dollars", 5_000L, "food", accountId = "usd"))

            val data = viewModel().uiState.value.data

            assertNotNull(data)
            assertEquals(InsightsEmpty.NoSpending, data.empty)
        }

    @Test
    fun `GIVEN only another currency account left out of the total WHEN created THEN the empty state still says so`() =
        runTest {
            accounts.upsert(testAccount("usd", includeInTotal = false, currency = "USD"))

            assertEquals(InsightsEmpty.OnlyOtherCurrencies, viewModel().uiState.value.data?.empty)
        }

    @Test
    fun `GIVEN a picked account WHEN the main currency changes THEN the selection is cleared and the totals follow`() =
        runTest {
            givenData()
            accounts.upsert(testAccount("usd", currency = "USD"))
            transactions.upsert(testExpense("dollars", 7_000L, "food", accountId = "usd"))
            val principal = MutableStateFlow("BRL")
            val viewModel = viewModel(principal = principal)
            viewModel.toggleAccount("b")
            assertEquals(setOf("b"), viewModel.uiState.value.filter.accountIds)

            principal.value = "USD"

            val state = viewModel.uiState.value
            assertEquals(emptySet(), state.filter.accountIds)
            assertEquals("USD", state.data?.currencyCode)
            assertEquals(7_000L, state.data?.totalCents)
            assertEquals(listOf("usd"), state.data?.accounts?.map { it.id })
        }

    @Test
    fun `GIVEN an archived account WHEN created THEN it has no chip and its spending still counts`() = runTest {
        givenData()
        accounts.upsert(testAccount("old").copy(archivedAt = TEST_NOW))
        transactions.upsert(testExpense("old-spending", 5_000L, "food", accountId = "old"))

        val data = viewModel().uiState.value.data

        assertNotNull(data)
        assertEquals(listOf("a", "b"), data.accounts.map { it.id })
        assertEquals(45_000L, data.totalCents)
    }

    private suspend fun givenArchivedDollars(date: LocalDate) {
        givenData()
        accounts.upsert(testAccount("usd", currency = "USD").copy(archivedAt = TEST_NOW))
        transactions.upsert(testExpense("dollars", 99_000L, "food", date, accountId = "usd"))
    }

    @Test
    fun `GIVEN an archived foreign account with spending in the period WHEN created THEN the note shows`() = runTest {
        givenArchivedDollars(TEST_TODAY)

        assertEquals(true, viewModel().uiState.value.data?.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN foreign spending only in the compared period WHEN created THEN there is no note`() = runTest {
        givenArchivedDollars(LocalDate(2026, 5, 10))

        assertEquals(false, viewModel().uiState.value.data?.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a foreign account without spending in the period WHEN created THEN there is no note`() = runTest {
        givenData()
        accounts.upsert(testAccount("usd", currency = "USD"))
        transactions.upsert(testExpense("dollars", 5_000L, "food", LocalDate(2026, 5, 10), accountId = "usd"))

        assertEquals(false, viewModel().uiState.value.data?.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a foreign account out of the total WHEN created THEN there is no note`() = runTest {
        givenData()
        accounts.upsert(testAccount("usd", includeInTotal = false, currency = "USD"))
        transactions.upsert(testExpense("dollars", 5_000L, "food", accountId = "usd"))

        assertEquals(false, viewModel().uiState.value.data?.hasOtherCurrencies)
    }


    @Test
    fun `GIVEN each period WHEN opening a category THEN only the ones ending today are named as open`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            listOf(
                InsightsPeriod.MONTH to "MONTH",
                InsightsPeriod.LAST_THREE_MONTHS to "LAST_THREE_MONTHS",
                InsightsPeriod.THIS_YEAR to "THIS_YEAR",
                InsightsPeriod.CUSTOM to null,
            ).forEach { (period, expected) ->
                viewModel.selectPeriod(period)
                viewModel.openCategory("food")
                val key = (awaitItem() as InsightsUiEvent.NavigateTo).navigationModel.navKey
                assertEquals(expected, (key as CategoryInsightNavKey).openPeriod, period.name)
            }
            viewModel.openMonth(YearMonth(2026, 5))
            viewModel.openCategory("food")
            val key = (awaitItem() as InsightsUiEvent.NavigateTo).navigationModel.navKey
            assertNull((key as CategoryInsightNavKey).openPeriod)
        }
    }

    @Test
    fun `GIVEN a shown entry WHEN data filter or tab change THEN only filter and tab animate again`() = runTest {
        givenData()
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.animateEntry)

        viewModel.entryAnimationShown(viewModel.uiState.value.entry!!)
        transactions.upsert(testExpense("food-later", 1_000L, "food"))
        assertFalse(viewModel.uiState.value.animateEntry)

        viewModel.setIncludePending(true)
        assertTrue(viewModel.uiState.value.animateEntry)

        viewModel.entryAnimationShown(viewModel.uiState.value.entry!!)
        viewModel.selectTab(InsightsTab.Flow)
        assertTrue(viewModel.uiState.value.animateEntry)
    }

    @Test
    fun `GIVEN no category picked WHEN there is spending THEN the first of the ranking is shown`() = runTest {
        givenData()

        val state = viewModel().uiState.value

        assertNull(state.selectedCategoryId)
        assertEquals("food", state.shownCategoryId)
        assertEquals("food", state.shownCategoryKey?.categoryId)
    }

    @Test
    fun `GIVEN the ranking WHEN picking another category THEN it is the one shown`() = runTest {
        givenData()
        val viewModel = viewModel()

        viewModel.selectCategory("rent")

        assertEquals("rent", viewModel.uiState.value.shownCategoryId)
        assertEquals("rent", viewModel.uiState.value.shownCategoryKey?.categoryId)
    }

    @Test
    fun `GIVEN a picked category WHEN a filter leaves it out THEN the first is shown until it comes back`() = runTest {
        givenData()
        val viewModel = viewModel()
        viewModel.selectCategory("rent")

        viewModel.toggleAccount("a")
        assertEquals("food", viewModel.uiState.value.shownCategoryId)

        viewModel.clearAccounts()
        assertEquals("rent", viewModel.uiState.value.shownCategoryId)
    }

    @Test
    fun `GIVEN a category that only spent before WHEN picking the drop THEN it is shown`() = runTest {
        givenData()
        transactions.upsert(testExpense("salary-before", 5_000L, "salary", LocalDate(2026, 5, 9)))
        val viewModel = viewModel()
        val drop = assertNotNull(viewModel.uiState.value.data?.drop?.id)
        assertFalse(viewModel.uiState.value.data!!.ranking.any { it.id == drop })

        viewModel.selectCategory(drop)

        assertEquals(drop, viewModel.uiState.value.shownCategoryId)
    }

    @Test
    fun `GIVEN nothing to show WHEN a category is picked THEN there is no category key`() = runTest {
        accounts.upsert(testAccount("a"))
        transactions.upsert(testIncome("pay", 90_000L))
        val viewModel = viewModel()

        viewModel.selectCategory("food")

        assertEquals(InsightsEmpty.OnlyIncome, viewModel.uiState.value.data?.empty)
        assertNull(viewModel.uiState.value.shownCategoryId)
        assertNull(viewModel.uiState.value.shownCategoryKey)
    }

    @Test
    fun `GIVEN the category shown by default WHEN tapped twice THEN its opening is sent once`() = runTest {
        givenData()
        val viewModel = viewModel()
        val opening = CommonAnalyticEvent.OpenScreen(CategoryInsightScreenAnalytic)
        verifySuspend(VerifyMode.exactly(0)) { analyticSender.sendEvent(opening) }

        viewModel.selectCategory("food")
        viewModel.selectCategory("food")

        verifySuspend(VerifyMode.exactly(1)) { analyticSender.sendEvent(opening) }
    }

    @Test
    fun `GIVEN empty insights WHEN a return run is bringing data THEN it loads and keeps the filter`() = runTest {
        val syncing = MutableStateFlow(false)
        val viewModel = viewModel(resumeSync = syncing)
        viewModel.previousMonth()
        val filter = viewModel.uiState.value.filter

        syncing.value = true
        givenData()

        assertEquals(InsightsStatus.Loading, viewModel.uiState.value.status)
        assertEquals(filter, viewModel.uiState.value.filter)

        syncing.value = false

        assertEquals(InsightsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(filter, viewModel.uiState.value.filter)
        assertNotNull(viewModel.uiState.value.data)
    }

    @Test
    fun `GIVEN no tag WHEN one appears THEN the tags row shows`() {
        val tags = MutableStateFlow(emptyList<Tag>())
        val viewModel = viewModel(tags = tags)
        assertFalse(viewModel.uiState.value.hasTags)

        tags.value = listOf(Tag("t1", "Viagem", TEST_NOW, TEST_NOW))

        assertTrue(viewModel.uiState.value.hasTags)
    }
}
