package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerAverageSpendTest : BaseTest() {

    private val paidOn = LocalDate(2026, 6, 2)

    private fun ledger(today: LocalDate, vararg entries: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(accounts = listOf(account()), transactions = entries.toList(), today = today)

    @Test
    fun `GIVEN confirmed expenses WHEN averaging THEN spreads them over every day of the month`() {
        val spent = transaction("rent", amountCents = -30_000L, settledOn = paidOn)

        assertEquals(1_000L, ledger(TODAY, spent).averageSpendPerDay())
    }

    @Test
    fun `GIVEN the first and the last day of the month WHEN averaging THEN the average is the same`() {
        val spent = transaction("rent", amountCents = -30_000L, settledOn = paidOn)

        assertEquals(1_000L, ledger(LocalDate(2026, 6, 1), spent).averageSpendPerDay())
        assertEquals(1_000L, ledger(LocalDate(2026, 6, 30), spent).averageSpendPerDay())
    }

    @Test
    fun `GIVEN a month with no spending WHEN averaging THEN it is zero`() {
        assertEquals(0L, ledger(TODAY).averageSpendPerDay())
    }

    @Test
    fun `GIVEN only pending or left out expenses WHEN averaging THEN they do not count`() {
        val pending = transaction("bill", amountCents = -30_000L)
        val outside = transaction("loan", amountCents = -30_000L, settledOn = paidOn, excludedFromTotals = true)

        assertEquals(0L, ledger(TODAY, pending, outside).averageSpendPerDay())
    }

    @Test
    fun `GIVEN a refund larger than the spending WHEN averaging THEN it never goes below zero`() {
        val refund = transaction("refund", amountCents = 5_000L, settledOn = paidOn)

        assertEquals(0L, ledger(TODAY, refund).averageSpendPerDay())
    }

    @Test
    fun `GIVEN a month with 28 days WHEN averaging THEN divides by 28`() {
        val day = LocalDate(2026, 2, 3)
        val spent = transaction("rent", amountCents = -28_000L, date = day, settledOn = day)

        assertEquals(1_000L, ledger(LocalDate(2026, 2, 10), spent).averageSpendPerDay())
    }
}
