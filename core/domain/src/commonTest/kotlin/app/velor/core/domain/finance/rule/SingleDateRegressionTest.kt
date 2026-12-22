package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Entries that used to be paid on a day other than their own: the totals below are the ones the ledger gave
 * with the payment date, and only the date and the paid mark are left to reach them.
 */
class SingleDateRegressionTest : BaseTest() {

    private val entries = listOf(
        // paid in June for May
        transaction("late", amountCents = -10_000L, date = LocalDate(2026, 5, 10), settled = true),
        // received in May for June
        transaction("early", TransactionType.INCOME, 50_000L, LocalDate(2026, 6, 5), settled = true),
        // installment of July paid in June
        transaction(
            "ahead", amountCents = -7_000L, date = LocalDate(2026, 7, 10), settled = true, seriesId = "s",
            installmentNumber = 2,
        ),
        transaction("open", amountCents = -3_000L, date = LocalDate(2026, 6, 20)),
    )
    private val ledger = Ledger(listOf(account("a", openingBalanceCents = 100_000L)), entries, TODAY)

    @Test
    fun `GIVEN entries once paid on other days WHEN reading balances THEN every paid one counts`() {
        assertEquals(133_000L, ledger.balance("a"))
        assertEquals(130_000L, ledger.forecastBalance("a"))
    }

    @Test
    fun `GIVEN entries once paid on other days WHEN reading the months THEN each counts in the month of its date`() {
        val may = ledger.monthSummary(YearMonth(2026, 5))
        val june = ledger.monthSummary(YearMonth(2026, 6))
        val july = ledger.monthSummary(YearMonth(2026, 7))

        assertEquals(0L to 10_000L, may.incomeCents to may.expenseCents)
        assertEquals(50_000L, june.incomeCents)
        assertEquals(3_000L, june.pendingExpenseCents)
        assertEquals(7_000L, july.expenseCents)
        assertEquals(0L, july.pendingExpenseCents)
    }
}
