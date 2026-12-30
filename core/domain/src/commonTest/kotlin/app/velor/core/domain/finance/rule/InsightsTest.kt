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
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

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
        settled = paid,
        accountId = accountId,
        categoryId = categoryId,
        excludedFromTotals = excluded,
    )

    private fun ledger(vararg entries: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(listOf(account(), account("off", includeInTotal = false)), entries.toList(), TODAY)

    private val november = LocalDate(2026, 5, 10)

    @Test
    fun `GIVEN this month WHEN reading the periods THEN it runs to today against the same days of the previous month`() {
        val periods = InsightsFilter().periods(TODAY)

        assertEquals(DateRange(LocalDate(2026, 6, 1), TODAY), periods.current)
        assertEquals(DateRange(LocalDate(2026, 5, 1), LocalDate(2026, 5, 15)), periods.previous)
    }

    @Test
    fun `GIVEN the 31st of March WHEN reading this month THEN the previous one stops at the end of February`() {
        val periods = InsightsFilter().periods(LocalDate(2026, 3, 31))

        assertEquals(DateRange(LocalDate(2026, 2, 1), LocalDate(2026, 2, 28)), periods.previous)
    }

    @Test
    fun `GIVEN the last day of a month WHEN reading this month THEN the previous one is whole`() {
        val periods = InsightsFilter().periods(LocalDate(2026, 2, 28))

        assertEquals(DateRange(LocalDate(2026, 1, 1), LocalDate(2026, 1, 31)), periods.previous)
    }

    @Test
    fun `GIVEN a closed month WHEN reading the periods THEN it is whole against the whole month before`() {
        val periods = InsightsFilter(month = YearMonth(2026, 1)).periods(TODAY)

        assertEquals(DateRange(LocalDate(2026, 1, 1), LocalDate(2026, 1, 31)), periods.current)
        assertEquals(DateRange(LocalDate(2025, 12, 1), LocalDate(2025, 12, 31)), periods.previous)
    }

    @Test
    fun `GIVEN a month after the current one WHEN reading the periods THEN it is the current one`() {
        assertEquals(InsightsFilter().periods(TODAY), InsightsFilter(month = YearMonth(2026, 7)).periods(TODAY))
    }

    @Test
    fun `GIVEN the 29th of February WHEN reading this year THEN the previous one stops at the 28th`() {
        val periods = InsightsFilter(InsightsPeriod.THIS_YEAR).periods(LocalDate(2028, 2, 29))

        assertEquals(DateRange(LocalDate(2027, 1, 1), LocalDate(2027, 2, 28)), periods.previous)
    }

    @Test
    fun `GIVEN this year WHEN reading the periods THEN the previous one stops at the same day`() {
        val periods = InsightsFilter(InsightsPeriod.THIS_YEAR).periods(TODAY)

        assertEquals(DateRange(LocalDate(2025, 1, 1), LocalDate(2025, 6, 15)), periods.previous)
    }

    @Test
    fun `GIVEN last three months WHEN reading the periods THEN the previous one is the three months before cut at the same day`() {
        val periods = InsightsFilter(InsightsPeriod.LAST_THREE_MONTHS).periods(TODAY)

        assertEquals(DateRange(LocalDate(2026, 4, 1), TODAY), periods.current)
        assertEquals(DateRange(LocalDate(2026, 1, 1), LocalDate(2026, 3, 15)), periods.previous)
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
            transaction("transfer", TransactionType.TRANSFER, -5_000L, TODAY, true, counterAccountId = "off"),
            transaction("adjust", TransactionType.ADJUSTMENT, -4_000L, TODAY, true),
        ).spendingReport(InsightsFilter(), categories)

        assertEquals(10_000L, report.totalCents)
        assertEquals(listOf("food"), report.categories.map { it.categoryId })
    }

    @Test
    fun `GIVEN the same data WHEN the month summary and the report are read THEN the totals match`() {
        val subject = ledger(
            spend("a", 10_000L, "food"),
            spend("b", 2_500L, "rent"),
            spend("x", 9_000L, "food", excluded = true),
        )

        assertEquals(
            subject.monthSummary().expenseCents,
            subject.spendingReport(InsightsFilter(), categories).totalCents,
        )
    }

    @Test
    fun `GIVEN pending entries WHEN reporting THEN only confirmed ones count unless pending is asked for`() {
        val subject = ledger(spend("paid", 10_000L, "food"), spend("pending", 4_000L, "food", paid = false))

        assertEquals(10_000L, subject.spendingReport(InsightsFilter(), categories).totalCents)
        assertEquals(14_000L, subject.spendingReport(InsightsFilter(includePending = true), categories).totalCents)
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
    fun `GIVEN two categories WHEN reporting THEN the bar is the share of the total and the tick shares its scale`() {
        val report = ledger(
            spend("f-now", 30_000L, "food"),
            spend("r-now", 10_000L, "rent"),
            spend("f-before", 10_000L, "food", november),
            spend("r-before", 100_000L, "rent", november),
        ).spendingReport(InsightsFilter(), categories)

        val food = report.categories.first { it.categoryId == "food" }
        val rent = report.categories.first { it.categoryId == "rent" }
        assertEquals(0.75f, food.fraction)
        assertEquals(0.25f, food.previousFraction)
        assertEquals(0.25f, rent.fraction)
        assertEquals(1f, rent.previousFraction)
        assertEquals(listOf(75, 25), report.categories.map { it.percent })
    }

    @Test
    fun `GIVEN no spending in the previous period WHEN reporting THEN there are no ticks`() {
        val report = ledger(spend("a", 6_000L, "food"), spend("b", 2_000L, "rent"))
            .spendingReport(InsightsFilter(), categories)

        assertEquals(0L, report.previousTotalCents)
        assertEquals(listOf(0.75f, 0.25f), report.categories.map { it.fraction })
        assertTrue(report.categories.all { it.previousFraction == null })
    }

    @Test
    fun `GIVEN a category new in a compared total WHEN reporting THEN its tick sits at zero and it is new`() {
        val report = ledger(spend("a", 6_000L, "food"), spend("b", 2_000L, "rent"), spend("c", 4_000L, "food", november))
            .spendingReport(InsightsFilter(), categories)

        val rent = report.categories.first { it.categoryId == "rent" }
        assertEquals(0f, rent.previousFraction)
        assertEquals(Variation.New, rent.variation)
    }

    @Test
    fun `GIVEN an entry paid after today WHEN reporting THEN the total counts it and the amount is reported apart`() {
        val report = ledger(
            spend("now", 10_000L, "food"),
            spend("later", 16_500L, "rent", LocalDate(2026, 6, 20)),
            spend("before", 8_000L, "food", november),
            spend("rent-before", 4_000L, "rent", november),
        ).spendingReport(InsightsFilter(), categories)

        assertEquals(26_500L, report.totalCents)
        assertEquals(16_500L, report.afterTodayCents)
        assertEquals(Variation.Change(-17), report.variation)
        assertNull(report.categories.first { it.categoryId == "rent" }.previousFraction)
        assertEquals(8_000f / 26_500f, report.categories.first { it.categoryId == "food" }.previousFraction)
    }

    @Test
    fun `GIVEN nothing paid after today WHEN reporting THEN the amount after today is zero`() {
        val report = ledger(spend("now", 10_000L, "food")).spendingReport(InsightsFilter(), categories)

        assertEquals(0L, report.afterTodayCents)
    }

    @Test
    fun `GIVEN only income WHEN reporting THEN nothing was spent`() {
        val report = ledger(transaction("in", TransactionType.INCOME, 50_000L, TODAY, true, categoryId = "salary"))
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
        ).categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)

        assertEquals(9_000L, detail.cents)
        assertEquals(90, detail.percent)
        assertEquals(6, detail.months.size)
        assertEquals(listOf(0L, 0L, 0L, 0L, 12_000L, 9_000L), detail.months.map { it.cents })
        assertEquals(2_400L, detail.averageCents)
        assertEquals(listOf("jun2", "jun"), detail.entries.map { it.id })
    }

    @Test
    fun `GIVEN a closed month WHEN detailing THEN the bars are the last six months only while it is one of them`() {
        val subject = ledger(spend("jun", 6_000L, "food"))
        fun lastBar(month: YearMonth) = subject
            .categoryDetail("food", DateRange(month.firstDay, month.lastDay), InsightsFilter(), categories)
            .months.last().month

        assertEquals(YearMonth(2026, 6), lastBar(YearMonth(2026, 1)))
        assertEquals(YearMonth(2025, 12), lastBar(YearMonth(2025, 12)))
    }

    @Test
    fun `GIVEN entries of the same day WHEN detailing THEN the last one created comes first`() {
        val older = spend("a", 1_000L, "food")
        val newer = spend("b", 2_000L, "food").copy(createdAt = older.createdAt + 1.minutes)

        val detail = ledger(older, newer)
            .categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)

        assertEquals(listOf("b", "a"), detail.entries.map { it.id })
    }

    @Test
    fun `GIVEN income and expense WHEN reading the flow THEN it has six months and the leftover can be negative`() {
        val flow = ledger(
            transaction("in-jun", TransactionType.INCOME, 50_000L, TODAY, true, categoryId = "salary"),
            spend("out-jun", 20_000L, "food"),
            spend("out-may", 80_000L, "food", november),
            transaction(
                "in-future",
                TransactionType.INCOME,
                9_000L,
                LocalDate(2026, 6, 30),
                false,
                categoryId = "salary",
            ),
        ).monthlyFlow(InsightsFilter())

        assertEquals(
            listOf(Month.JANUARY, Month.FEBRUARY, Month.MARCH, Month.APRIL, Month.MAY, Month.JUNE),
            flow.map { it.month.month },
        )
        assertEquals(30_000L, flow.last().leftoverCents)
        assertEquals(-80_000L, flow[4].leftoverCents)
        assertEquals(0L, flow.first().incomeCents)
    }

    private fun statementLedger() = Ledger(
        listOf(account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)),
        listOf(
            spend("paid", 10_000L, "food"),
            transaction(
                "installment",
                amountCents = -30_000L,
                date = LocalDate(2026, 6, 25),
                categoryId = "food",
                installmentNumber = 1,
            ),
            transaction(
                "advance",
                amountCents = -7_000L,
                date = LocalDate(2026, 6, 28),
                settled = true,
                categoryId = "rent",
            ),
            spend("overdue", 50_000L, "rent", LocalDate(2026, 6, 5), paid = false),
            transaction("salary", TransactionType.INCOME, 80_000L, TODAY, true, categoryId = "salary"),
            transaction("late", TransactionType.INCOME, 9_000L, LocalDate(2026, 6, 6), false, categoryId = "salary"),
        ),
        TODAY,
    )

    @Test
    fun `GIVEN a statement installment paid in advance and an overdue pending WHEN the month is read THEN home ledger and insights agree`() {
        val subject = statementLedger()
        val summary = subject.monthSummary()
        val report = subject.spendingReport(InsightsFilter(), categories)
        val flow = subject.monthlyFlow(InsightsFilter()).last()

        assertEquals(47_000L, summary.expenseCents)
        assertEquals(80_000L, summary.incomeCents)
        assertEquals(summary.expenseCents, report.totalCents)
        assertEquals(summary.incomeCents, report.incomeCents)
        assertEquals(summary.expenseCents, flow.expenseCents)
        assertEquals(summary.incomeCents, flow.incomeCents)
    }

    @Test
    fun `GIVEN an overdue pending bigger than anything paid WHEN reading the biggest spending THEN it is the biggest paid one`() {
        val subject = ledger(
            spend("paid", 10_000L, "food"),
            spend("overdue", 200_000L, "rent", LocalDate(2026, 6, 5), paid = false),
        )

        assertEquals("food", subject.biggestSpending(categories)?.categoryId)
        assertEquals(10_000L, subject.biggestSpending(categories)?.cents)
    }

    @Test
    fun `GIVEN a category spent in one month of the year WHEN opening it from this year THEN the detail total is the row total`() {
        val subject = ledger(spend("trip", 4_000L, "food", LocalDate(2026, 3, 10)), spend("jun", 500L, "rent"))
        val filter = InsightsFilter(InsightsPeriod.THIS_YEAR)
        val row = subject.spendingReport(filter, categories).categories.first { it.categoryId == "food" }

        assertEquals(row.cents, subject.categoryDetail("food", filter.periods(TODAY).current, filter, categories).cents)
    }

    @Test
    fun `GIVEN a first month with entries WHEN averaging THEN only closed months from it count`() {
        val subject = ledger(
            spend("jan", 6_000L, "food", LocalDate(2026, 1, 10)),
            spend("feb", 6_000L, "food", LocalDate(2026, 2, 10)),
            spend("mar", 6_000L, "food", LocalDate(2026, 3, 10)),
            spend("apr", 6_000L, "food", LocalDate(2026, 4, 10)),
            spend("may", 6_000L, "food", LocalDate(2026, 5, 10)),
            spend("jun", 1_000L, "food", LocalDate(2026, 6, 10)),
        )

        assertEquals(
            6_000L,
            subject.categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)
                .averageCents,
        )
    }

    @Test
    fun `GIVEN a ledger with only the open month WHEN averaging THEN there is no average`() {
        val subject = ledger(spend("jun", 6_000L, "food"))

        assertNull(
            subject.categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)
                .averageCents,
        )
    }

    @Test
    fun `GIVEN a tiny base WHEN comparing THEN the percentage neither overflows nor reads 100 for a partial drop`() {
        assertEquals(Variation.Change(-99), variationOf(1L, 250L))
        assertEquals(Variation.Change(-100), variationOf(0L, 250L))
        assertEquals(Variation.Change(999), variationOf(Long.MAX_VALUE / 200, 1L))
    }

    @Test
    fun `GIVEN a previous period that spent more WHEN ranking THEN the only category fills the bar`() {
        val subject = ledger(
            spend("now", 1_000L, "food"),
            spend("before", 4_000L, "rent", november),
        )

        val food = subject.spendingReport(InsightsFilter(), categories).categories.single()

        assertEquals(1f, food.fraction)
        assertEquals(0f, food.previousFraction)
    }

    @Test
    fun `GIVEN a category that spent last period too WHEN ranking THEN the tick sits on the same scale`() {
        val subject = ledger(
            spend("now", 4_000L, "food"),
            spend("before", 2_000L, "food", november),
        )

        val food = subject.spendingReport(InsightsFilter(), categories).categories.single()

        assertEquals(1f, food.fraction)
        assertEquals(0.5f, food.previousFraction)
    }

    @Test
    fun `GIVEN a category with a confirmed entry after today WHEN ranking THEN it has no tick`() {
        val subject = ledger(
            spend("now", 10_000L, "food"),
            spend("statement", 50_000L, "food", LocalDate(2026, 6, 25)),
            spend("before", 20_000L, "food", november),
            spend("rent-now", 30_000L, "rent"),
            spend("rent-before", 15_000L, "rent", november),
        )

        val ranking = subject.spendingReport(InsightsFilter(), categories).categories.associateBy { it.categoryId }

        assertNull(ranking.getValue("food").previousFraction)
        assertEquals(15_000f / 90_000f, ranking.getValue("rent").previousFraction)
    }

    @Test
    fun `GIVEN no spending in the previous period WHEN ranking THEN there is no tick`() {
        val subject = ledger(spend("now", 4_000L, "food"))

        assertNull(subject.spendingReport(InsightsFilter(), categories).categories.single().previousFraction)
    }

    @Test
    fun `GIVEN closed months WHEN reading the detail THEN the average line is on the scale of the tallest month`() {
        val subject = ledger(
            spend("feb", 8_000L, "food", LocalDate(2026, 2, 10)),
            spend("mar", 4_000L, "food", LocalDate(2026, 3, 10)),
            spend("jun", 1_000L, "food"),
        )

        val detail =
            subject.categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)

        assertEquals(0.375f, detail.averageFraction)
    }

    @Test
    fun `GIVEN only the open month WHEN reading the detail THEN there is no average line`() {
        val subject = ledger(spend("jun", 1_000L, "food"))

        assertNull(
            subject.categoryDetail("food", DateRange(LocalDate(2026, 6, 1), TODAY), InsightsFilter(), categories)
                .averageFraction,
        )
    }

    private val laterThisMonth = LocalDate(2026, 6, 25)

    private fun billLedger() = ledger(
        spend("now", 10_000L, "food"),
        spend("bill", 4_000L, "food", laterThisMonth, paid = false),
        spend("rent-now", 1_000L, "rent"),
        spend("next-month", 7_000L, "food", LocalDate(2026, 7, 1), paid = false),
    )

    @Test
    fun `GIVEN pending asked for WHEN a period reaches today THEN a bill due later this month counts everywhere`() {
        val subject = billLedger()

        listOf(InsightsPeriod.MONTH, InsightsPeriod.LAST_THREE_MONTHS, InsightsPeriod.THIS_YEAR).forEach {
            val filter = InsightsFilter(it, includePending = true)
            val report = subject.spendingReport(filter, categories)
            val row = report.categories.first { category -> category.categoryId == "food" }
            val detail = subject.categoryDetail("food", filter.periods(TODAY).current, filter, categories)

            assertEquals(15_000L, report.totalCents, "$it")
            assertEquals(listOf("food", "rent"), report.categories.map { category -> category.categoryId }, "$it")
            assertEquals(14_000L, row.cents, "$it")
            assertEquals(row.cents, detail.cents, "$it")
            assertEquals(listOf("bill", "now"), detail.entries.map { entry -> entry.id }, "$it")
            assertEquals(row.cents, detail.months.last().cents, "$it")
            assertEquals(15_000L, subject.monthlyFlow(filter).last().expenseCents, "$it")
        }
        assertEquals(11_000L, subject.monthSummary().expenseCents)
        assertEquals(4_000L, subject.monthSummary().pendingExpenseCents)
    }

    @Test
    fun `GIVEN pending not asked for WHEN reporting THEN a bill due later this month stays out`() {
        val subject = billLedger()

        listOf(InsightsPeriod.MONTH, InsightsPeriod.LAST_THREE_MONTHS, InsightsPeriod.THIS_YEAR).forEach {
            val filter = InsightsFilter(it)
            assertEquals(11_000L, subject.spendingReport(filter, categories).totalCents, "$it")
            assertEquals(
                10_000L,
                subject.categoryDetail("food", filter.periods(TODAY).current, filter, categories).cents,
                "$it",
            )
            assertEquals(11_000L, subject.monthlyFlow(filter).last().expenseCents, "$it")
        }
        assertEquals(11_000L, subject.monthSummary().expenseCents)
        assertEquals(4_000L, subject.monthSummary().pendingExpenseCents)
    }

    @Test
    fun `GIVEN a closed period WHEN including pending THEN it stops at its own end`() {
        val subject = ledger(
            spend("may", 3_000L, "food", november, paid = false),
            spend("now", 10_000L, "food"),
            spend("bill", 4_000L, "food", laterThisMonth, paid = false),
        )

        val lastMonth = InsightsFilter(month = YearMonth(2026, 5), includePending = true)
        val closed = InsightsFilter(
            InsightsPeriod.CUSTOM,
            DateRange(LocalDate(2026, 6, 1), LocalDate(2026, 6, 14)),
            includePending = true,
        )

        assertEquals(3_000L, subject.spendingReport(lastMonth, categories).totalCents)
        assertEquals(0L, subject.spendingReport(closed, categories).totalCents)
    }

    @Test
    fun `GIVEN a pending bill after today WHEN comparing THEN it is reported apart and left out of the variations`() {
        val report = ledger(
            spend("now", 10_000L, "food"),
            spend("bill", 50_000L, "food", laterThisMonth, paid = false),
            spend("before", 20_000L, "food", november),
            spend("rent-now", 30_000L, "rent"),
            spend("rent-before", 15_000L, "rent", november),
        ).spendingReport(InsightsFilter(includePending = true), categories)

        val ranking = report.categories.associateBy { it.categoryId }
        assertEquals(90_000L, report.totalCents)
        assertEquals(50_000L, report.afterTodayCents)
        assertEquals(Variation.Change(14), report.variation)
        assertEquals(CategoryChange("rent", 15_000L), report.biggestRise)
        assertEquals(CategoryChange("food", -10_000L), report.biggestDrop)
        assertEquals(Variation.Change(-50), ranking.getValue("food").variation)
        assertNull(ranking.getValue("food").previousFraction)
        assertEquals(15_000f / 90_000f, ranking.getValue("rent").previousFraction)
    }

    private fun archivedLedger(archived: Boolean = true) = Ledger(
        listOf(account(), account("old", archived = archived)),
        listOf(
            spend("kept", 1_000L, "food"),
            spend("old-paid", 2_000L, "food", accountId = "old"),
            spend("old-pending", 4_000L, "food", laterThisMonth, paid = false, accountId = "old"),
        ),
        TODAY,
    )

    @Test
    fun `GIVEN an archived account WHEN no account is picked THEN it is not offered and its entries still count`() {
        val subject = archivedLedger()

        val report = subject.spendingReport(InsightsFilter(includePending = true), categories)

        assertEquals(listOf("a"), subject.insightsAccounts.map { it.id })
        assertEquals(7_000L, report.totalCents)
        assertEquals(3_000L, subject.spendingReport(InsightsFilter(), categories).totalCents)
    }

    @Test
    fun `GIVEN a picked account WHEN it is archived THEN it leaves the scoped filter`() {
        val filter = InsightsFilter(accountIds = setOf("old"))

        assertEquals(setOf("old"), archivedLedger(archived = false).scopedInsightsFilter(filter).accountIds)
        assertEquals(emptySet(), archivedLedger().scopedInsightsFilter(filter).accountIds)
    }

    private fun parcelLedger(
        today: LocalDate,
        closingDay: Int,
        parcelDay: Int,
        months: List<Int>,
        vararg others: app.velor.core.domain.finance.model.FinancialTransaction,
    ) = Ledger(
        listOf(account(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = closingDay)),
        months.map {
            transaction(
                "parcel-$it",
                amountCents = -50_000L,
                date = LocalDate(2026, it, parcelDay),
                categoryId = "rent",
                installmentNumber = it,
            )
        } + others,
        today,
    )

    private fun custom(start: LocalDate, end: LocalDate) =
        InsightsFilter(period = InsightsPeriod.CUSTOM, customRange = DateRange(start, end))

    private fun SpendingReport.totals() = totalCents to previousTotalCents

    @Test
    fun `GIVEN the statement of this month open WHEN comparing with the previous one THEN both leave the installment out`() {
        val subject = parcelLedger(
            LocalDate(2026, 12, 12), 25, 5, listOf(11, 12),
            spend("nov", 100_000L, "food", LocalDate(2026, 11, 3)),
            spend("dec", 100_000L, "food", LocalDate(2026, 12, 3)),
        )

        assertEquals(100_000L to 100_000L, subject.spendingReport(InsightsFilter(), categories).totals())
        assertEquals(
            150_000L to 150_000L,
            subject.spendingReport(InsightsFilter(includePending = true), categories).totals(),
        )
    }

    @Test
    fun `GIVEN a custom period with an open statement WHEN comparing THEN the later closing leaves the previous one`() {
        val subject = parcelLedger(
            LocalDate(2026, 12, 15), 20, 10, listOf(11, 12),
            spend("before", 30_000L, "food", LocalDate(2026, 11, 1)),
        )
        val filter = custom(LocalDate(2026, 11, 14), LocalDate(2026, 12, 14))

        assertEquals(30_000L, subject.spendingReport(filter, categories).previousTotalCents)
    }

    @Test
    fun `GIVEN the statement of this month closed WHEN comparing two weeks of it THEN nothing leaves the previous one`() {
        val subject = parcelLedger(LocalDate(2026, 12, 16), 15, 5, listOf(12))
        val filter = custom(LocalDate(2026, 12, 8), LocalDate(2026, 12, 14))

        assertEquals(50_000L, subject.spendingReport(filter, categories).previousTotalCents)
    }

    @Test
    fun `GIVEN the statement closing today WHEN comparing two weeks THEN nothing leaves the previous one`() {
        val subject = parcelLedger(LocalDate(2026, 12, 15), 15, 5, listOf(12))
        val filter = custom(LocalDate(2026, 12, 9), LocalDate(2026, 12, 15))

        assertEquals(50_000L, subject.spendingReport(filter, categories).previousTotalCents)
    }

    @Test
    fun `GIVEN a month that is over WHEN comparing it THEN nothing leaves the previous one`() {
        val subject = parcelLedger(LocalDate(2026, 12, 15), 25, 5, listOf(10, 11))
        val filter = InsightsFilter(month = YearMonth(2026, 11))

        assertEquals(50_000L to 50_000L, subject.spendingReport(filter, categories).totals())
    }
}
