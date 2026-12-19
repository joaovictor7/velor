package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InsightsTest : BaseTest() {

    private val food = category("food", CategoryFlow.EXPENSE)
    private val rent = category("rent", CategoryFlow.EXPENSE)
    private val other = category("other", CategoryFlow.EXPENSE, DefaultCategory.OTHER_EXPENSE.key)
    private val salary = category("salary", CategoryFlow.INCOME)
    private val categories = listOf(food, rent, other, salary)

    private fun category(id: String, flow: CategoryFlow, systemKey: String? = null) =
        Category(id, id, "XX", flow, systemKey, NOW, NOW)

    private fun spend(
        id: String,
        cents: Long,
        categoryId: String,
        date: LocalDate = TODAY,
        paid: Boolean = true,
        accountId: String = "a",
        excluded: Boolean = false,
    ) = transaction(
        id,
        amountCents = -cents,
        date = date,
        settledOn = date.takeIf { paid },
        accountId = accountId,
        categoryId = categoryId,
        excludedFromTotals = excluded,
    )

    private fun ledger(vararg entries: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(listOf(account(), account("off", includeInTotal = false)), entries.toList(), TODAY)

    private val november = LocalDate(2026, 5, 10)

    @Test
    fun `GIVEN this month WHEN reading the periods THEN it runs to today against the whole previous month`() {
        val periods = InsightsFilter().periods(TODAY)

        assertEquals(DateRange(LocalDate(2026, 6, 1), TODAY), periods.current)
        assertEquals(DateRange(LocalDate(2026, 5, 1), LocalDate(2026, 5, 31)), periods.previous)
    }

    @Test
    fun `GIVEN last three months WHEN reading the periods THEN the previous one is the three months before`() {
        val periods = InsightsFilter(InsightsPeriod.LAST_THREE_MONTHS).periods(TODAY)

        assertEquals(DateRange(LocalDate(2026, 4, 1), TODAY), periods.current)
        assertEquals(DateRange(LocalDate(2026, 1, 1), LocalDate(2026, 3, 31)), periods.previous)
    }

    @Test
    fun `GIVEN a custom range WHEN reading the periods THEN the previous one has the same number of days`() {
        val range = DateRange(LocalDate(2026, 6, 1), LocalDate(2026, 6, 10))
        val periods = InsightsFilter(InsightsPeriod.CUSTOM, range).periods(TODAY)

        assertEquals(range, periods.current)
        assertEquals(DateRange(LocalDate(2026, 5, 22), LocalDate(2026, 5, 31)), periods.previous)
    }

    @Test
    fun `GIVEN a previous value of zero WHEN comparing THEN it is new and never a percentage`() {
        assertEquals(Variation.New, variationOf(500L, 0L))
        assertEquals(Variation.None, variationOf(0L, 0L))
        assertEquals(Variation.Flat, variationOf(500L, 500L))
        assertEquals(Variation.Change(-100), variationOf(0L, 500L))
        assertEquals(Variation.Change(25), variationOf(1_250L, 1_000L))
        assertEquals(Variation.Change(1), variationOf(10_001L, 10_000L))
    }

    @Test
    fun `GIVEN thirds WHEN rounding the shares THEN they add up to exactly 100`() {
        assertEquals(100, roundedShares(listOf(1L, 1L, 1L)).sum())
        assertEquals(listOf(34, 33, 33), roundedShares(listOf(1L, 1L, 1L)))
        assertEquals(100, roundedShares(listOf(5L, 7L, 11L, 13L, 17L, 19L, 23L)).sum())
        assertEquals(listOf(0, 0), roundedShares(listOf(0L, 0L)))
    }

    @Test
    fun `GIVEN entries that do not count WHEN reporting THEN they stay out of the total and the ranking`() {
        val report = ledger(
            spend("ok", 10_000L, "food"),
            spend("excluded", 99_000L, "food", excluded = true),
            spend("outside", 77_000L, "food", accountId = "off"),
            transaction("transfer", TransactionType.TRANSFER, -5_000L, TODAY, TODAY, counterAccountId = "off"),
            transaction("adjust", TransactionType.ADJUSTMENT, -4_000L, TODAY, TODAY),
        ).spendingReport(InsightsFilter(), categories)

        assertEquals(10_000L, report.totalCents)
        assertEquals(listOf("food"), report.categories.map { it.categoryId })
    }

    @Test
    fun `GIVEN the same data WHEN the month summary and the report are read THEN the totals match`() {
        val subject = ledger(spend("a", 10_000L, "food"), spend("b", 2_500L, "rent"), spend("x", 9_000L, "food", excluded = true))

        assertEquals(subject.monthSummary().expenseCents, subject.spendingReport(InsightsFilter(), categories).totalCents)
    }

    @Test
    fun `GIVEN pending entries WHEN only confirmed is on THEN they leave the report`() {
        val subject = ledger(spend("paid", 10_000L, "food"), spend("pending", 4_000L, "food", paid = false))

        assertEquals(14_000L, subject.spendingReport(InsightsFilter(), categories).totalCents)
        assertEquals(10_000L, subject.spendingReport(InsightsFilter(confirmedOnly = true), categories).totalCents)
    }

    @Test
    fun `GIVEN accounts picked WHEN reporting THEN only their entries count`() {
        val subject = Ledger(
            listOf(account("a"), account("b")),
            listOf(spend("one", 1_000L, "food", accountId = "a"), spend("two", 3_000L, "food", accountId = "b")),
            TODAY,
        )

        assertEquals(3_000L, subject.spendingReport(InsightsFilter(accountIds = setOf("b")), categories).totalCents)
    }

    @Test
    fun `GIVEN a deleted category WHEN reporting THEN its spending goes to Outros`() {
        val report = ledger(spend("gone", 8_000L, "deleted"), spend("kept", 2_000L, "food"))
            .spendingReport(InsightsFilter(), categories)

        assertEquals(listOf("other", "food"), report.categories.map { it.categoryId })
        assertEquals(listOf(80, 20), report.categories.map { it.percent })
    }

    @Test
    fun `GIVEN a rise and a drop WHEN reporting THEN the biggest of each is named and the new one is new`() {
        val report = ledger(
            spend("f-now", 30_000L, "food"),
            spend("f-before", 10_000L, "food", november),
            spend("r-now", 5_000L, "rent"),
            spend("r-before", 12_000L, "rent", november),
            spend("o-now", 4_000L, "other"),
        ).spendingReport(InsightsFilter(), categories)

        assertEquals(CategoryChange("food", 20_000L), report.biggestRise)
        assertEquals(CategoryChange("rent", -7_000L), report.biggestDrop)
        assertEquals(Variation.New, report.categories.first { it.categoryId == "other" }.variation)
        assertEquals(Variation.Change(77), report.variation)
        assertEquals(22_000L, report.previousTotalCents)
    }

    @Test
    fun `GIVEN nothing before WHEN reporting THEN there is no drop and the total is new`() {
        val report = ledger(spend("a", 1_000L, "food")).spendingReport(InsightsFilter(), categories)

        assertNull(report.biggestDrop)
        assertEquals(Variation.New, report.variation)
        assertEquals(CategoryChange("food", 1_000L), report.biggestRise)
    }

    @Test
    fun `GIVEN only income WHEN reporting THEN nothing was spent`() {
        val report = ledger(transaction("in", TransactionType.INCOME, 50_000L, TODAY, TODAY, categoryId = "salary"))
            .spendingReport(InsightsFilter(), categories)

        assertEquals(0L, report.totalCents)
        assertTrue(report.categories.isEmpty())
    }

    @Test
    fun `GIVEN a category over six months WHEN detailing THEN it has six bars the average and the month entries`() {
        val detail = ledger(
            spend("jun", 6_000L, "food", LocalDate(2026, 6, 10)),
            spend("jun2", 3_000L, "food", LocalDate(2026, 6, 12)),
            spend("jun-rent", 1_000L, "rent", LocalDate(2026, 6, 11)),
            spend("may", 12_000L, "food", LocalDate(2026, 5, 3)),
            spend("jan", 99_000L, "food", LocalDate(2025, 12, 3)),
        ).categoryDetail("food", YearMonth(2026, 6), InsightsFilter(), categories)

        assertEquals(9_000L, detail.cents)
        assertEquals(10_000L, detail.monthTotalCents)
        assertEquals(90, detail.percent)
        assertEquals(6, detail.months.size)
        assertEquals(listOf(0L, 0L, 0L, 0L, 12_000L, 9_000L), detail.months.map { it.cents })
        assertEquals(3_500L, detail.averageCents)
        assertEquals(listOf("jun2", "jun"), detail.entries.map { it.id })
    }

    @Test
    fun `GIVEN income and expense WHEN reading the flow THEN it has three months and the leftover can be negative`() {
        val flow = ledger(
            transaction("in-jun", TransactionType.INCOME, 50_000L, TODAY, TODAY, categoryId = "salary"),
            spend("out-jun", 20_000L, "food"),
            spend("out-may", 80_000L, "food", november),
            transaction("in-future", TransactionType.INCOME, 9_000L, LocalDate(2026, 6, 30), null, categoryId = "salary"),
        ).monthlyFlow(InsightsFilter())

        assertEquals(listOf(Month.APRIL, Month.MAY, Month.JUNE), flow.map { it.month.month })
        assertEquals(30_000L, flow.last().leftoverCents)
        assertEquals(-80_000L, flow[1].leftoverCents)
        assertEquals(0L, flow.first().incomeCents)
    }
}
