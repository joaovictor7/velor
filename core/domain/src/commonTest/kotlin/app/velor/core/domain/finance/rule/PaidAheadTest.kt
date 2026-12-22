package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaidAheadTest : BaseTest() {

    private val yesterday = TODAY.plus(-1, DateTimeUnit.DAY)
    private val tomorrow = TODAY.plus(1, DateTimeUnit.DAY)
    private val nextMonth = TODAY.plus(1, DateTimeUnit.MONTH)
    private val plain = account("a", openingBalanceCents = 100_000L)
    private val card = account("a", openingBalanceCents = 100_000L, settleInstallmentsFrom = LocalDate(2026, 1, 1))

    private val purchase = series(
        kind = SeriesKind.INSTALLMENT,
        amountCents = -10_000L,
        installments = 4,
        startDate = LocalDate(2026, 4, 10),
    )
    private val purchaseTransactions: List<FinancialTransaction> =
        planNewSeries(purchase, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts

    private val monthly = series(startDate = LocalDate(2026, 4, 10))
    private val monthlyTransactions: List<FinancialTransaction> =
        planNewSeries(monthly, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts

    private fun editInstallment(
        target: FinancialTransaction,
        edit: OccurrenceEdit,
        today: LocalDate = TODAY,
        transactions: List<FinancialTransaction> = purchaseTransactions,
        accounts: List<FinancialAccount> = listOf(plain),
    ) = planOccurrenceEdit(purchase, transactions, target.id, SeriesScope.THIS_ONLY, edit, accounts, today, NOW)

    @Test
    fun `GIVEN dates around today WHEN asking if an entry can be paid THEN only installments pass in the future`() {
        listOf(yesterday, TODAY).forEach {
            assertTrue(canSettleEntry(it, TODAY))
            assertTrue(canSettleEntry(it, TODAY, installment = true))
        }
        listOf(tomorrow, nextMonth).forEach {
            assertFalse(canSettleEntry(it, TODAY))
            assertTrue(canSettleEntry(it, TODAY, installment = true))
        }
    }

    @Test
    fun `GIVEN a payment ahead WHEN computing the payment date THEN it is never after today`() {
        val pending = transaction("p", date = nextMonth)

        assertEquals(TODAY, settledOnForEntry(true, nextMonth, TODAY, pending))
        assertEquals(TODAY, settledOnForEntry(true, nextMonth, TODAY, null))
        assertEquals(yesterday, settledOnForEntry(true, yesterday, TODAY, null))
        assertEquals(TODAY, settledOnForEntry(true, TODAY, TODAY, null))
        assertNull(settledOnForEntry(false, nextMonth, TODAY, pending))
    }

    @Test
    fun `GIVEN an installment of next month paid today WHEN reading the ledger THEN it leaves the balance and is neither pending nor counted twice`() {
        val date = LocalDate(2026, 7, 10)
        val paid = transaction("p", amountCents = -10_000L, date = date, settledOn = TODAY, seriesId = "s", installmentNumber = 2)
        val open = paid.copy(settledOn = null)
        val ledger = Ledger(listOf(plain), listOf(paid), TODAY)
        val pendingLedger = Ledger(listOf(plain), listOf(open), TODAY)

        assertEquals(TransactionStatus.SETTLED, ledger.status(paid))
        assertEquals(90_000L, ledger.balance("a"))
        assertTrue(ledger.toResolve().isEmpty())
        val june = ledger.monthSummary(YearMonth(2026, 6))
        assertEquals(0L, june.expenseCents)
        assertEquals(0L, june.pendingExpenseCents)
        val july = ledger.monthSummary(YearMonth(2026, 7))
        assertEquals(10_000L, july.expenseCents)
        assertEquals(0L, july.pendingExpenseCents)
        assertEquals(90_000L, ledger.forecastBalance("a", YearMonth(2026, 7)))
        assertEquals(pendingLedger.forecastBalance("a", YearMonth(2026, 7)), ledger.forecastBalance("a", YearMonth(2026, 7)))
        assertEquals(pendingLedger.freePerDay(), ledger.freePerDay())
        assertEquals(pendingLedger.monthSummary(YearMonth(2026, 6)), june)
    }

    @Test
    fun `GIVEN an installment later this month paid today WHEN reading the ledger THEN it counts as spent now and not as missing to pay`() {
        val date = LocalDate(2026, 6, 25)
        val paid = transaction("p", amountCents = -10_000L, date = date, settledOn = TODAY, seriesId = "s", installmentNumber = 1)
        val ledger = Ledger(listOf(plain), listOf(paid), TODAY)

        val summary = ledger.monthSummary(YearMonth(2026, 6))

        assertEquals(10_000L, summary.expenseCents)
        assertEquals(0L, summary.pendingExpenseCents)
        assertEquals(90_000L, ledger.balance("a"))
        assertEquals(90_000L, ledger.forecastBalance("a"))
        assertTrue(ledger.toResolve().isEmpty())
    }

    @Test
    fun `GIVEN a marked installment paid ahead WHEN reading the ledger THEN it counts in its statement month only`() {
        val paid = transaction(
            "p", amountCents = -10_000L, date = TODAY, settledOn = TODAY, seriesId = "s", installmentNumber = 1,
            onNextStatement = true,
        )
        val ledger = Ledger(listOf(card), listOf(paid), TODAY)

        assertEquals(TransactionStatus.SETTLED, ledger.status(paid))
        assertEquals(90_000L, ledger.balance("a"))
        assertEquals(0L, ledger.monthSummary(YearMonth(2026, 6)).expenseCents)
        assertEquals(10_000L, ledger.monthSummary(YearMonth(2026, 7)).expenseCents)
        assertEquals(0L, ledger.monthSummary(YearMonth(2026, 7)).pendingExpenseCents)
        assertTrue(ledger.toResolve().isEmpty())
    }

    @Test
    fun `GIVEN a future installment WHEN paying only this THEN it is paid on its own date and keeps the mark`() {
        val future = purchaseTransactions.single { it.installmentNumber == 4 }
        val marked = future.copy(onNextStatement = true)
        val others = purchaseTransactions.map { if (it.id == marked.id) marked else it }

        listOf(LocalDate(2026, 7, 10), LocalDate(2026, 7, 9), LocalDate(2026, 6, 10)).forEach { today ->
            val result = editInstallment(marked, OccurrenceEdit(settled = true), today, others, listOf(card))

            val written = result.getOrNull()!!.upserts.single { it.id == marked.id }
            assertEquals(marked.date, written.settledOn)
            assertEquals(marked.date, written.date)
            assertTrue(written.onNextStatement)
        }
    }

    @Test
    fun `GIVEN an unmarked future installment WHEN paying only this THEN it is paid on its own date and keeps it`() {
        val future = purchaseTransactions.single { it.installmentNumber == 4 }

        val written = editInstallment(future, OccurrenceEdit(settled = true)).getOrNull()!!.upserts.single { it.id == future.id }

        assertEquals(LocalDate(2026, 7, 10), written.settledOn)
        assertEquals(LocalDate(2026, 7, 10), written.date)
    }

    @Test
    fun `GIVEN a paid ahead installment WHEN turning it off THEN it is pending and a paid one moved to the future keeps its payment`() {
        val future = purchaseTransactions.single { it.installmentNumber == 4 }.copy(settledOn = TODAY)
        val withPaid = purchaseTransactions.map { if (it.id == future.id) future else it }

        val pending = editInstallment(future, OccurrenceEdit(settled = false), transactions = withPaid)
            .getOrNull()!!.upserts.single { it.id == future.id }
        val moved = editInstallment(future, OccurrenceEdit(date = LocalDate(2026, 9, 10)), transactions = withPaid)
            .getOrNull()!!.upserts.single { it.id == future.id }

        assertNull(pending.settledOn)
        assertEquals(TODAY, moved.settledOn)
        assertEquals(LocalDate(2026, 9, 10), moved.date)
    }

    @Test
    fun `GIVEN an installment paid by the statement WHEN moved to a future month THEN it is pending and the switch pays it ahead`() {
        val onStatement = purchaseTransactions.single { it.installmentNumber == 2 }
        val moveTo = LocalDate(2026, 8, 10)

        val untouched = editInstallment(onStatement, OccurrenceEdit(date = moveTo), accounts = listOf(card))
            .getOrNull()!!.upserts.single { it.id == onStatement.id }
        val paidAhead = editInstallment(onStatement, OccurrenceEdit(date = moveTo, settled = true), accounts = listOf(card))
            .getOrNull()!!.upserts.single { it.id == onStatement.id }

        assertNull(untouched.settledOn)
        assertEquals(moveTo, paidAhead.settledOn)
        assertEquals(moveTo, paidAhead.date)
    }

    @Test
    fun `GIVEN a monthly occurrence in the future WHEN paying only this THEN it still fails`() {
        val future = monthlyTransactions.first { it.occurrenceMonth == YearMonth(2026, 7) }

        val result = planOccurrenceEdit(
            monthly, monthlyTransactions, future.id, SeriesScope.THIS_ONLY, OccurrenceEdit(settled = true),
            listOf(plain), TODAY, NOW,
        )

        assertEquals(FinanceError.FutureSettlement, assertIs<FinanceResult.Failure>(result).error)
    }
}
