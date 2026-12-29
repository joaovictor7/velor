package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TagReportTest {

    private val categories = listOf("food", "rent", "pay").map {
        val flow = if (it == "pay") CategoryFlow.INCOME else CategoryFlow.EXPENSE
        Category(it, it, "XX", flow, createdAt = NOW, updatedAt = NOW)
    }
    private val accounts = listOf(account("a"), account("usd", currency = "USD"))

    private fun entry(
        id: String,
        cents: Long,
        date: LocalDate = TODAY,
        settled: Boolean = true,
        accountId: String = "a",
        categoryId: String = "food",
        excluded: Boolean = false,
        tagged: Boolean = true,
    ) = transaction(
        id,
        type = if (cents < 0) TransactionType.EXPENSE else TransactionType.INCOME,
        amountCents = cents,
        date = date,
        settled = settled,
        accountId = accountId,
        categoryId = categoryId,
        excludedFromTotals = excluded,
    ).copy(
        tagIds = if (tagged) listOf("trip") else listOf("other"),
        currency = if (accountId == "usd") "USD" else "BRL",
    )

    private fun report(vararg entries: FinancialTransaction) =
        Ledger(accounts, entries.toList(), TODAY).tagReport("trip", categories)

    @Test
    fun paidAndPendingAreKeptApart() {
        val report = report(
            entry("1", -3_000),
            entry("2", -1_000, settled = false),
            entry("3", 5_000, categoryId = "pay"),
            entry("4", 700, settled = false, categoryId = "pay"),
            entry("5", -99_000, tagged = false),
        )

        val brl = report.currencies.single()
        assertEquals(3_000, brl.spentCents)
        assertEquals(5_000, brl.incomeCents)
        assertEquals(1_000, brl.toPayCents)
        assertEquals(700, brl.toReceiveCents)
        assertEquals(4, report.count)
    }

    @Test
    fun entriesOutOfTheTotalsAreListedButNotAdded() {
        val report = report(entry("1", -3_000), entry("2", -500, excluded = true))

        assertEquals(3_000, report.currencies.single().spentCents)
        assertEquals(2, report.count)
    }

    @Test
    fun currenciesAreNeverAddedAndThePrincipalComesFirst() {
        val report = report(entry("1", -200, accountId = "usd"), entry("2", -300))

        assertEquals(listOf("BRL", "USD"), report.currencies.map { it.currency })
        assertEquals(listOf(300L, 200L), report.currencies.map { it.spentCents })
    }

    @Test
    fun theSplitByCategoryFollowsTheAmounts() {
        val report = report(entry("1", -1_000), entry("2", -3_000, categoryId = "rent"))

        val block = report.currencies.single()
        assertEquals(TransactionType.EXPENSE, block.splitType)
        assertEquals(listOf("rent", "food"), block.splitCategories.map { it.categoryId })
        assertEquals(listOf(75, 25), block.splitCategories.map { it.percent })
        assertEquals(listOf(0.75f, 0.25f), block.splitCategories.map { it.fraction })
    }

    @Test
    fun aTagWithOnlyIncomeSplitsTheIncome() {
        val block = report(entry("1", 1_000, categoryId = "pay")).currencies.single()

        assertEquals(TransactionType.INCOME, block.splitType)
        assertEquals(listOf("pay"), block.splitCategories.map { it.categoryId })
    }

    @Test
    fun futureEntriesComeLaterNearestFirstAndTheRestNewestFirst() {
        val report = report(
            entry("old", -1, date = LocalDate(2026, 6, 1)),
            entry("today", -1),
            entry("far", -1, date = LocalDate(2026, 8, 1), settled = false),
            entry("near", -1, date = LocalDate(2026, 7, 1), settled = false),
        )

        assertEquals(listOf("today", "old"), report.entries.map { it.id })
        assertEquals(listOf("near", "far"), report.upcoming.map { it.id })
    }

    @Test
    fun aTagWithoutEntriesGivesAnEmptyReport() {
        val report = report(entry("1", -1, tagged = false))

        assertEquals(0, report.count)
        assertEquals(emptyList(), report.currencies)
    }
}
