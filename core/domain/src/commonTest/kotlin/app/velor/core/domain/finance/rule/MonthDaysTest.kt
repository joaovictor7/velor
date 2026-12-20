package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class MonthDaysTest {

    private fun ledger(vararg transactions: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(listOf(account(id = "a"), account(id = "off", includeInTotal = false)), transactions.toList(), TODAY)

    @Test
    fun `GIVEN pending entries in several months WHEN listing due days THEN only the current month days appear`() {
        val days = ledger(
            transaction(id = "may", date = LocalDate(2026, 5, 30)),
            transaction(id = "d3", date = LocalDate(2026, 6, 3)),
            transaction(id = "d20", date = LocalDate(2026, 6, 20)),
            transaction(id = "d20b", date = LocalDate(2026, 6, 20)),
            transaction(id = "paid", date = LocalDate(2026, 6, 8), settledOn = TODAY),
            transaction(id = "july", date = LocalDate(2026, 7, 2)),
        ).dueDays()

        assertEquals(setOf(3, 20), days)
    }

    @Test
    fun `GIVEN spending shares WHEN summarizing THEN the ruler and the sign-in summary read the same days`() {
        val ledger = ledger(
            transaction(id = "t1", date = LocalDate(2026, 6, 2), amountCents = -4_000L, settledOn = TODAY),
            transaction(id = "t2", date = LocalDate(2026, 6, 3), amountCents = -2_000L, settledOn = TODAY),
            transaction(id = "off", date = LocalDate(2026, 6, 4), amountCents = -9_000L, accountId = "off", settledOn = TODAY),
            transaction(id = "pending", date = LocalDate(2026, 6, 5), amountCents = -9_000L),
        )

        assertEquals(ledger.toLastAccess("u").spendingShares, ledger.dailySpendingShares())
        assertEquals(listOf(0, 100, 50, 0), ledger.dailySpendingShares().take(4))
    }

    @Test
    fun `GIVEN adjustments and future entries WHEN taking the latest THEN they are left out and the order is newest first`() {
        val latest = ledger(
            transaction(id = "old", date = LocalDate(2026, 5, 20), settledOn = TODAY),
            transaction(id = "new", date = LocalDate(2026, 6, 12), settledOn = TODAY),
            transaction(id = "adjust", type = TransactionType.ADJUSTMENT, date = LocalDate(2026, 6, 14), settledOn = TODAY),
            transaction(id = "future", date = LocalDate(2026, 6, 25)),
        ).latestTransactions(limit = 5)

        assertEquals(listOf("new", "old"), latest.map { it.id })
    }

    @Test
    fun `GIVEN a month WHEN taking the latest THEN only that month is kept and the limit applies`() {
        val ledger = ledger(
            transaction(id = "may", date = LocalDate(2026, 5, 20), settledOn = TODAY),
            transaction(id = "j1", date = LocalDate(2026, 6, 1), settledOn = TODAY),
            transaction(id = "j2", date = LocalDate(2026, 6, 2), settledOn = TODAY),
            transaction(id = "j3", date = LocalDate(2026, 6, 3), settledOn = TODAY),
        )

        assertEquals(listOf("j3", "j2"), ledger.latestTransactions(limit = 2, month = YearMonth(2026, 6)).map { it.id })
    }

    @Test
    fun `GIVEN the middle of the month WHEN counting the days left THEN today is included`() {
        assertEquals(16, ledger().daysLeftInMonth())
    }
}
