package app.velor.core.domain.finance.rule

import kotlin.test.assertTrue
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class LedgerMonthTest : BaseTest() {

    private fun income(id: String, cents: Long, date: LocalDate = TODAY, settled: Boolean = false) =
        transaction(id, TransactionType.INCOME, cents, date, settled)

    private fun installment(id: String, month: Int, number: Int = 1, autoSettle: Boolean = true) = transaction(
        id,
        date = LocalDate(2026, month, 10),
        installmentNumber = number,
        seriesId = "s",
        autoSettle = autoSettle,
    )

    @Test
    fun `GIVEN settled and pending income and expense WHEN summarizing THEN entered and left count only settled`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(
                income("in-paid", 100_000L, settled = true),
                income("in-pending", 30_000L),
                transaction("out-paid", amountCents = -40_000L, settled = true),
                transaction("out-pending", amountCents = -7_000L),
            ),
            today = TODAY,
        )

        val summary = ledger.monthSummary()

        assertEquals(100_000L, summary.incomeCents)
        assertEquals(40_000L, summary.expenseCents)
        assertEquals(30_000L, summary.pendingIncomeCents)
        assertEquals(7_000L, summary.pendingExpenseCents)
        assertEquals(60_000L, summary.resultCents)
        assertEquals(83_000L, summary.forecastResultCents)
    }

    @Test
    fun `GIVEN transactions in other months or excluded from totals WHEN summarizing THEN they are left out`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(
                transaction("may", amountCents = -1_000L, date = LocalDate(2026, 5, 31), settled = true),
                transaction("july", amountCents = -2_000L, date = LocalDate(2026, 7, 1), settled = true),
                transaction("hidden", amountCents = -4_000L, settled = true, excludedFromTotals = true),
                transaction("june", amountCents = -8_000L, settled = true),
            ),
            today = TODAY,
        )

        assertEquals(8_000L, ledger.monthSummary().expenseCents)
        assertEquals(1_000L, ledger.monthSummary(YearMonth(2026, 5)).expenseCents)
    }

    @Test
    fun `GIVEN the option turned on in June WHEN reading statuses THEN installments before the option stay pending`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)

        assertEquals(TransactionStatus.PENDING, ledger.status(installment("may", 5)))
        assertEquals(TransactionStatus.ON_STATEMENT, ledger.status(installment("june", 6)))
    }

    @Test
    fun `GIVEN the option on WHEN reading statuses THEN a future month installment stays pending`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)

        assertEquals(TransactionStatus.ON_STATEMENT, ledger.status(installment("april", 4)))
        assertEquals(TransactionStatus.ON_STATEMENT, ledger.status(installment("june", 6)))
        assertEquals(TransactionStatus.PENDING, ledger.status(installment("july", 7)))
    }

    @Test
    fun `GIVEN the option on WHEN an installment was taken off the statement THEN it is pending again`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)

        assertEquals(TransactionStatus.PENDING, ledger.status(installment("june", 6, autoSettle = false)))
    }

    @Test
    fun `GIVEN the option on WHEN reading the status of a non installment or a paid one THEN the option does not apply`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)

        assertEquals(TransactionStatus.PENDING, ledger.status(transaction("plain", date = LocalDate(2026, 6, 10))))
        assertEquals(
            TransactionStatus.SETTLED,
            ledger.status(installment("paid", 6).copy(settled = true)),
        )
    }

    @Test
    fun `GIVEN an installment on the statement WHEN computing balance THEN it already leaves the balance`() {
        val acc = account(openingBalanceCents = 50_000L, settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)
        val ledger = Ledger(
            listOf(acc),
            listOf(installment("june", 6).copy(amountCents = -3_000L)),
            TODAY,
        )

        assertEquals(47_000L, ledger.balance("a"))
        assertEquals(3_000L, ledger.monthSummary().expenseCents)
    }

    @Test
    fun `GIVEN overdue current future and statement items WHEN resolving THEN lists the overdue and current pending by date`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)
        val ledger = Ledger(
            accounts = listOf(acc),
            transactions = listOf(
                transaction("june-25", date = LocalDate(2026, 6, 25)),
                transaction("march", date = LocalDate(2026, 3, 3)),
                transaction("july", date = LocalDate(2026, 7, 1)),
                transaction("paid", date = LocalDate(2026, 6, 1), settled = true),
                installment("statement", 6),
                transaction("june-02", date = LocalDate(2026, 6, 2)),
            ),
            today = TODAY,
        )

        assertEquals(listOf("march", "june-02", "june-25"), ledger.toResolve().map(FinancialTransaction::id))
    }

    @Test
    fun `GIVEN a surplus mid month WHEN computing free per day THEN spreads it over the days left including today`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(
                income("salary", 100_000L, settled = true),
                transaction("rent", amountCents = -60_000L, settled = true),
                transaction("bill", amountCents = -10_000L, date = LocalDate(2026, 6, 20)),
            ),
            today = TODAY,
        )

        // 1.000 - 600 - 100 = 300,00 over the 16 days from 15 to 30 June.
        assertEquals(FreePerDay(cents = 1_875L, overspent = false), ledger.freePerDay())
    }

    @Test
    fun `GIVEN the last day of the month WHEN computing free per day THEN divides by one day`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(income("salary", 9_000L, settled = true)),
            today = LocalDate(2026, 6, 30),
        )

        assertEquals(FreePerDay(cents = 9_000L, overspent = false), ledger.freePerDay())
    }

    @Test
    fun `GIVEN more expenses than income WHEN computing free per day THEN shows zero and flags the overspend`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(
                income("salary", 10_000L, settled = true),
                transaction("rent", amountCents = -12_000L, settled = true),
            ),
            today = TODAY,
        )

        assertEquals(FreePerDay(cents = 0L, overspent = true), ledger.freePerDay())
    }

    @Test
    fun `GIVEN a pending expense WHEN computing free per day THEN pending items reduce the leftover`() {
        val ledger = Ledger(
            accounts = listOf(account()),
            transactions = listOf(
                income("salary", 16_000L, settled = true),
                transaction("bill", amountCents = -1_600L),
            ),
            today = TODAY,
        )

        assertFalse(ledger.freePerDay().overspent)
        assertEquals(900L, ledger.freePerDay().cents)
    }


    @Test
    fun `GIVEN a period end WHEN asking the counted end THEN it reaches the month end only from today on`() {
        val ledger = Ledger(emptyList(), emptyList(), TODAY)

        assertEquals(LocalDate(2026, 6, 14), ledger.countedEnd(LocalDate(2026, 6, 14)))
        assertEquals(LocalDate(2026, 5, 31), ledger.countedEnd(LocalDate(2026, 5, 31)))
        assertEquals(LocalDate(2026, 6, 30), ledger.countedEnd(TODAY))
        assertEquals(LocalDate(2026, 6, 30), ledger.countedEnd(LocalDate(2026, 6, 16)))
        assertEquals(LocalDate(2026, 8, 31), ledger.countedEnd(LocalDate(2026, 8, 2)))
    }

    private fun statementStatus(day: Int, today: LocalDate, month: Int = 6): TransactionStatus {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = day)
        return Ledger(listOf(acc), emptyList(), today).status(installment("p", month))
    }

    @Test
    fun `GIVEN a closing day WHEN reading the status around it THEN it is paid from that day on`() {
        assertEquals(TransactionStatus.PENDING, statementStatus(20, LocalDate(2026, 6, 19)))
        assertEquals(TransactionStatus.ON_STATEMENT, statementStatus(20, LocalDate(2026, 6, 20)))
        assertEquals(TransactionStatus.ON_STATEMENT, statementStatus(20, LocalDate(2026, 6, 21)))
    }

    @Test
    fun `GIVEN a closing day of 31 WHEN the month is February THEN it closes on its last day`() {
        assertEquals(TransactionStatus.PENDING, statementStatus(31, LocalDate(2026, 2, 27), month = 2))
        assertEquals(TransactionStatus.ON_STATEMENT, statementStatus(31, LocalDate(2026, 2, 28), month = 2))
    }

    @Test
    fun `GIVEN the option on without a closing day WHEN the months pass THEN nothing is paid by the statement`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = null)
        val item = installment("p", 5)
        val ledger = Ledger(listOf(acc), listOf(item), TODAY)

        assertEquals(TransactionStatus.PENDING, ledger.status(item))
        assertFalse(ledger.awaitsStatement(item))
        assertEquals(0L, ledger.balance("a"))
        assertEquals(listOf(item), ledger.toResolve())
        assertTrue(ledger.isOverdue(item))
    }

    @Test
    fun `GIVEN installments waiting for the statement WHEN reading what is due THEN only the forecast holds them`() {
        val acc = account(
            openingBalanceCents = 10_000L,
            settleInstallmentsFrom = LocalDate(2026, 1, 1),
            statementClosingDay = 20,
        )
        val earlier = installment("earlier", 6)
        val onToday = transaction("today", date = TODAY, installmentNumber = 2, seriesId = "s")
        val bill = transaction("bill", amountCents = -300L, date = LocalDate(2026, 6, 1))
        val ledger = Ledger(listOf(acc), listOf(earlier, onToday, bill), TODAY)

        assertTrue(ledger.awaitsStatement(earlier))
        assertTrue(ledger.awaitsStatement(onToday))
        assertEquals(listOf(bill), ledger.toResolve())
        assertEquals(listOf(CurrencyAmount("BRL", -300L)), ledger.toResolveTotals())
        assertFalse(ledger.isOverdue(earlier))
        assertFalse(ledger.isDueToday(onToday))
        assertEquals(LocalDate(2026, 6, 20), ledger.dueDate(earlier))
        assertEquals(10_000L, ledger.balance("a"))
        assertEquals(7_700L, ledger.forecastBalance("a"))
    }
}
