package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NextStatementTest {

    private val card = account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 1)
    private val plain = account("plain")
    private val usd = account(
        "usd", currency = "USD", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 1,
    )
    private val hidden = account(
        "hidden", includeInTotal = false, settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 1,
    )
    private val food = Category("c", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)

    private fun month(year: Int, month: Int): YearMonth = LocalDate(year, month, 1).yearMonth

    private fun parcel(
        number: Int,
        date: LocalDate,
        marked: Boolean = true,
        settled: Boolean = false,
        accountId: String = "a",
        amount: Long = -10_000L,
    ) = transaction(
        "p$number", amountCents = amount, date = date, settled = settled, accountId = accountId,
        seriesId = "s", installmentNumber = number, onNextStatement = marked,
    )

    private fun ledger(today: LocalDate, vararg items: FinancialTransaction) =
        Ledger(listOf(card, plain, usd, hidden), items.toList(), today)

    private fun FinanceResult<SeriesWrite>.upserts() = (this as FinanceResult.Success).value.upserts

    @Test
    fun `GIVEN a marked installment WHEN asking the counting month THEN it is the month after its date`() {
        assertEquals(month(2027, 1), parcel(1, LocalDate(2026, 12, 20)).countingMonth)
        assertEquals(month(2026, 12), parcel(1, LocalDate(2026, 12, 20), marked = false).countingMonth)
        assertEquals(month(2026, 2), countingMonth(LocalDate(2026, 1, 31), onNextStatement = true))
        assertEquals(
            LocalDate(2026, 2, 28),
            parcel(1, LocalDate(2026, 1, 31), accountId = "plain").dueDate,
        )
        assertEquals(LocalDate(2026, 2, 1), parcel(1, LocalDate(2026, 1, 31)).countingDate)
    }

    @Test
    fun `GIVEN marked installments WHEN each date arrives THEN it is paid and still counts in the statement month`() {
        val parcels = listOf(
            parcel(1, LocalDate(2026, 12, 26)),
            parcel(2, LocalDate(2027, 1, 26)),
            parcel(3, LocalDate(2027, 2, 26)),
        )
        val items = parcels.toTypedArray()
        val before = ledger(LocalDate(2026, 12, 31), *items)
        val january = ledger(LocalDate(2027, 1, 1), *items)
        val february = ledger(LocalDate(2027, 2, 1), *items)

        assertEquals(
            listOf(TransactionStatus.ON_STATEMENT, TransactionStatus.PENDING, TransactionStatus.PENDING),
            parcels.map { before.status(it) },
        )
        assertEquals(-10_000L, before.balance("a"))
        assertEquals(0L, before.monthSummary().expenseCents)
        assertEquals(10_000L, before.monthSummary(month(2027, 1)).expenseCents)
        assertEquals(
            listOf(TransactionStatus.ON_STATEMENT, TransactionStatus.PENDING, TransactionStatus.PENDING),
            parcels.map { january.status(it) },
        )
        assertEquals(-10_000L, january.balance("a"))
        assertEquals(10_000L, january.monthSummary().expenseCents)
        assertEquals(0L, january.monthSummary().pendingExpenseCents)
        assertTrue(january.toResolve().isEmpty())
        assertEquals(-20_000L, february.balance("a"))
    }

    @Test
    fun `GIVEN an account without a statement WHEN the statement month starts THEN a marked installment stays pending`() {
        val item = parcel(1, LocalDate(2026, 12, 20), accountId = "plain")

        assertEquals(TransactionStatus.PENDING, ledger(LocalDate(2027, 1, 5), item).status(item))
    }

    @Test
    fun `GIVEN a marked installment on the statement WHEN marking it pending THEN it leaves the statement`() {
        val item = parcel(1, LocalDate(2026, 12, 20))
        val ledger = ledger(LocalDate(2027, 1, 5), item)

        val pending = item.markPending(ledger, NOW)

        assertFalse(pending.autoSettle)
        assertEquals(TransactionStatus.PENDING, ledger(LocalDate(2027, 1, 5), pending).status(pending))
    }

    @Test
    fun `GIVEN a marked installment paid ahead WHEN marking it pending THEN its date still pays it`() {
        val item = parcel(1, LocalDate(2026, 12, 20), settled = true)

        val pending = item.markPending(ledger(LocalDate(2026, 12, 19), item), NOW)

        assertTrue(pending.autoSettle)
        assertEquals(TransactionStatus.PENDING, ledger(LocalDate(2026, 12, 19), pending).status(pending))
        assertEquals(TransactionStatus.ON_STATEMENT, ledger(LocalDate(2026, 12, 20), pending).status(pending))
    }

    @Test
    fun `GIVEN a marked installment on the statement WHEN the account drops it THEN it is kept paid`() {
        val started = parcel(1, LocalDate(2026, 12, 20))
        val future = parcel(2, LocalDate(2027, 1, 20))

        val change = withoutInstallmentSettlement(card, listOf(started, future), LocalDate(2027, 1, 5), NOW)

        assertEquals(listOf("p1"), change.settledInstallments.map { it.id })
    }

    @Test
    fun `GIVEN a marked installment on the statement WHEN editing only this to a later month THEN it goes pending`() {
        val item = parcel(1, LocalDate(2026, 5, 20))

        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), listOf(item), "p1", SeriesScope.THIS_ONLY,
            OccurrenceEdit(date = LocalDate(2026, 6, 20)), listOf(card), TODAY, NOW,
        ).upserts().single()

        assertFalse(written.settled)
        assertEquals(TransactionStatus.PENDING, ledger(TODAY, written).status(written))
    }

    @Test
    fun `GIVEN a marked installment on the statement WHEN moving it later as paid THEN it is paid`() {
        val today = LocalDate(2026, 6, 15)
        val item = parcel(1, LocalDate(2026, 5, 20))

        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), listOf(item), "p1", SeriesScope.THIS_ONLY,
            OccurrenceEdit(date = LocalDate(2026, 6, 20), settled = true), listOf(card), today, NOW,
        ).upserts().single()

        assertTrue(written.settled)
        assertEquals(TransactionStatus.SETTLED, ledger(today, written).status(written))
    }

    @Test
    fun `GIVEN the statement turned off and on again WHEN asking the status THEN only the new one holds March`() {
        val parcels = (1..3).map { parcel(it, LocalDate(2027, it, 10), marked = false) }
        val off = withoutInstallmentSettlement(card, parcels, LocalDate(2027, 1, 15), NOW)
        val today = LocalDate(2027, 3, 12)
        val on = off.account.copy(statementClosingDay = 1).withInstallmentSettlement(today, NOW)
        val written = parcels.map { parcel -> off.settledInstallments.firstOrNull { it.id == parcel.id } ?: parcel }
        val ledger = Ledger(listOf(on), written, today)

        assertEquals(
            listOf(TransactionStatus.SETTLED, TransactionStatus.PENDING, TransactionStatus.ON_STATEMENT),
            written.map { ledger.status(it) },
        )
    }

    @Test
    fun `GIVEN a pending marked installment WHEN in the purchase month THEN only the forecast balance has it`() {
        val ledger = ledger(LocalDate(2026, 12, 19), parcel(1, LocalDate(2026, 12, 20)))

        val december = ledger.monthSummary()
        assertEquals(0L, december.pendingExpenseCents)
        assertEquals(0L, december.expenseCents)
        assertEquals(emptyList(), ledger.toResolve())
        assertEquals(-10_000L, ledger.forecastBalance("a"))
        assertEquals(-10_000L, ledger.totalForecast())
        assertEquals(-10_000L, ledger.forecastBalance("a", month(2027, 1)))
        assertEquals(10_000L, ledger.monthSummary(month(2027, 1)).pendingExpenseCents)
        assertEquals(0L, ledger.accountMonthSummary("a", month(2026, 12)).pendingExpenseCents)
        assertEquals(10_000L, ledger.accountMonthSummary("a", month(2027, 1)).pendingExpenseCents)
    }

    @Test
    fun `GIVEN a marked installment off the statement WHEN in the purchase month THEN the forecast leaves it out`() {
        val ledger = ledger(LocalDate(2026, 12, 19), parcel(1, LocalDate(2026, 12, 20)).copy(autoSettle = false))

        assertEquals(0L, ledger.forecastBalance("a"))
        assertEquals(-10_000L, ledger.forecastBalance("a", month(2027, 1)))
        assertEquals(emptyList(), ledger.toResolve())
    }

    @Test
    fun `GIVEN a marked installment off the statement WHEN its month starts THEN it is to resolve not overdue`() {
        val item = parcel(1, LocalDate(2026, 12, 20)).copy(autoSettle = false)
        val first = ledger(LocalDate(2027, 1, 1), item)
        val last = ledger(LocalDate(2027, 1, 31), item)
        val after = ledger(LocalDate(2027, 2, 1), item)

        assertEquals(listOf(item), first.toResolve())
        assertEquals(10_000L, first.monthSummary().pendingExpenseCents)
        assertFalse(first.isOverdue(item))
        assertFalse(last.isOverdue(item))
        assertTrue(after.isOverdue(item))
        assertEquals(setOf(1), first.dueDays())
    }

    @Test
    fun `GIVEN a marked installment paid by hand early WHEN summing THEN it counts in the statement month`() {
        val item = parcel(1, LocalDate(2026, 12, 20), settled = true)
        val ledger = ledger(LocalDate(2026, 12, 26), item)

        assertEquals(-10_000L, ledger.balance("a"))
        assertEquals(0L, ledger.monthSummary().expenseCents)
        assertEquals(10_000L, ledger.monthSummary(month(2027, 1)).expenseCents)
        assertEquals(emptyList(), ledger.toResolve())
    }

    @Test
    fun `GIVEN installments across the year WHEN comparing marked and plain THEN the sum of the months is the same`() {
        val today = LocalDate(2027, 3, 10)
        val dates = listOf(LocalDate(2026, 11, 20), LocalDate(2026, 12, 20), LocalDate(2027, 1, 20))
        val plainParcels = dates.mapIndexed { index, date -> parcel(index + 1, date, marked = false) }
        val markedParcels = dates.mapIndexed { index, date ->
            parcel(index + 1, date, settled = true)
        }
        val months = (0 until 6).map { LocalDate(2026, 11, 1).plus(it, DateTimeUnit.MONTH).yearMonth }

        fun total(items: List<FinancialTransaction>) =
            months.sumOf { ledger(today, *items.toTypedArray()).monthSummary(it).expenseCents }

        assertEquals(30_000L, total(plainParcels))
        assertEquals(30_000L, total(markedParcels))
    }

    @Test
    fun `GIVEN a marked installment WHEN computing free per day THEN only the statement month feels it`() {
        val item = parcel(1, LocalDate(2026, 12, 20), amount = -300_000L)
        val income = transaction(
            "i", type = TransactionType.INCOME, amountCents = 600_000L,
            date = LocalDate(2026, 12, 25), settled = true,
        )
        val december = ledger(LocalDate(2026, 12, 26), item, income)
        val january = ledger(LocalDate(2027, 1, 2), item, income)

        assertEquals(600_000L / 6, december.freePerDay().cents)
        assertEquals(0L, january.freePerDay().cents)
        assertTrue(january.freePerDay().overspent)
    }

    @Test
    fun `GIVEN a marked installment of a foreign card WHEN summing THEN it counts only for that currency`() {
        val item = parcel(1, LocalDate(2026, 12, 20), accountId = "usd", settled = true)
        val ledger = ledger(LocalDate(2027, 1, 5), item)

        assertEquals(10_000L, ledger.monthSummary(month(2027, 1), "USD").expenseCents)
        assertEquals(0L, ledger.monthSummary(month(2027, 1)).expenseCents)
        assertEquals(0L, ledger.monthSummary(month(2026, 12), "USD").expenseCents)
    }

    @Test
    fun `GIVEN an account out of the home balance WHEN marking THEN only its own statement shows it`() {
        val item = parcel(1, LocalDate(2026, 12, 20), accountId = "hidden")
        val ledger = ledger(LocalDate(2027, 1, 5), item)

        assertEquals(0L, ledger.monthSummary().pendingExpenseCents)
        assertEquals(10_000L, ledger.accountMonthSummary("hidden", month(2027, 1)).expenseCents)
        assertEquals(0L, ledger.accountMonthSummary("hidden", month(2026, 12)).pendingExpenseCents)
    }

    @Test
    fun `GIVEN a day with only a marked installment WHEN totalling the day THEN there is no total`() {
        val item = parcel(1, LocalDate(2026, 12, 20))
        val ledger = ledger(LocalDate(2026, 12, 26), item)

        assertEquals(emptyList(), ledger.dayTotals(StatementDay(item.date, listOf(item))))
    }

    @Test
    fun `GIVEN a marked installment paid early WHEN reading Insights THEN it counts in the statement month`() {
        val item = parcel(1, LocalDate(2026, 12, 20))
        val filter = InsightsFilter()
        val inDecember = ledger(LocalDate(2026, 12, 26), item).spendingReport(filter, listOf(food))
        val inJanuary = ledger(LocalDate(2027, 1, 5), item).spendingReport(filter, listOf(food))

        assertEquals(0L, inDecember.totalCents)
        assertEquals(10_000L, inJanuary.totalCents)
        val flow = ledger(LocalDate(2027, 1, 5), item).monthlyFlow(filter)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 10_000L), flow.map { it.expenseCents })
    }

    @Test
    fun `GIVEN a custom period in the purchase month WHEN reading Insights THEN a marked installment stays out`() {
        val item = parcel(1, LocalDate(2026, 12, 20), settled = true)
        val filter = InsightsFilter(
            period = InsightsPeriod.CUSTOM,
            customRange = DateRange(LocalDate(2026, 12, 15), LocalDate(2026, 12, 31)),
        )
        val january = InsightsFilter(
            period = InsightsPeriod.CUSTOM,
            customRange = DateRange(LocalDate(2027, 1, 1), LocalDate(2027, 1, 3)),
        )

        assertEquals(0L, ledger(LocalDate(2027, 1, 5), item).spendingReport(filter, listOf(food)).totalCents)
        assertEquals(10_000L, ledger(LocalDate(2027, 1, 5), item).spendingReport(january, listOf(food)).totalCents)
    }

    @Test
    fun `GIVEN a marked installment of the 31st in a short month WHEN drawing the ruler THEN it lands on day 1`() {
        val item = parcel(1, LocalDate(2026, 1, 31))
        val shares = ledger(LocalDate(2026, 2, 15), item).dailySpendingShares()

        assertEquals(28, shares.size)
        assertEquals(100, shares.first())
        assertEquals(setOf(0), shares.drop(1).toSet())
    }

    @Test
    fun `GIVEN a marked installment out of an installment WHEN validating THEN it is refused`() {
        val loose = transaction("x", date = TODAY, onNextStatement = true)

        assertEquals(FinanceError.NextStatementNotAllowed, (loose.validated() as FinanceResult.Failure).error)
        assertTrue(parcel(1, TODAY).validated() is FinanceResult.Success)
    }

    @Test
    fun `GIVEN a marked installment WHEN editing only this with a new date THEN the mark stays`() {
        val parcels = listOf(parcel(1, LocalDate(2026, 3, 20)), parcel(2, LocalDate(2026, 4, 20)))
        val edit = OccurrenceEdit(date = LocalDate(2026, 3, 25))

        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), parcels, "p1", SeriesScope.THIS_ONLY, edit,
            listOf(card, plain), TODAY, NOW,
        ).upserts()

        assertTrue(written.single().onNextStatement)
        assertEquals(LocalDate(2026, 3, 25), written.single().date)
    }

    @Test
    fun `GIVEN a marked installment WHEN moving it to an account without a statement THEN it loses the mark`() {
        val target = parcel(1, LocalDate(2026, 7, 20))
        val parcels = listOf(target, parcel(2, LocalDate(2026, 8, 20)))
        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), parcels, "p1", SeriesScope.THIS_ONLY,
            OccurrenceEdit(accountId = "plain"), listOf(card, plain), TODAY, NOW,
        ).upserts()

        assertFalse(written.single().onNextStatement)
        assertFalse(nextStatementAfterMove(target, target.copy(accountId = "plain"), plain))
        assertTrue(nextStatementAfterMove(target, target.copy(accountId = "usd"), usd))
        assertEquals(
            OccurrencePayment.PENDING,
            occurrencePaymentAfterEdit(target, "plain", target.date, null, listOf(card, plain), TODAY),
        )
    }

    @Test
    fun `GIVEN marked installments WHEN editing this and next to another account THEN pending ones follow the rule`() {
        val paid = parcel(1, LocalDate(2026, 3, 20), settled = true)
        val parcels = listOf(paid, parcel(2, LocalDate(2026, 6, 20)), parcel(3, LocalDate(2026, 7, 20)))

        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 3), parcels, "p1", SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(accountId = "plain"), listOf(card, plain), TODAY, NOW,
        ).upserts()

        assertEquals(listOf("p2", "p3"), written.map { it.id })
        assertTrue(written.none { it.onNextStatement })
    }

    @Test
    fun `GIVEN a marked installment WHEN counting those joining another statement THEN it counts too`() {
        val parcels = listOf(
            parcel(1, LocalDate(2026, 3, 20), marked = false, accountId = "plain"),
            parcel(2, LocalDate(2026, 4, 20), accountId = "plain"),
        )

        val count = installmentsMovingToStatement(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), parcels, "p1", SeriesScope.THIS_AND_NEXT,
            "a", listOf(card, plain), LocalDate(2026, 7, 15),
        )

        assertEquals(2, count)
    }

    @Test
    fun `GIVEN marked and plain pending items WHEN listing what to resolve THEN the order follows the due date`() {
        val marked = parcel(1, LocalDate(2026, 12, 20)).copy(autoSettle = false)
        val plainPending = transaction("t", date = LocalDate(2027, 1, 10), accountId = "a", settled = false)

        val items = ledger(LocalDate(2027, 1, 15), marked, plainPending).toResolve()

        assertEquals(listOf("t", "p1"), items.map { it.id })
    }

    @Test
    fun `GIVEN a marked installment on the statement WHEN moved to an account without one THEN it stays paid`() {
        val item = parcel(1, LocalDate(2026, 5, 20))

        val written = planOccurrenceEdit(
            series(kind = SeriesKind.INSTALLMENT, installments = 2), listOf(item), "p1", SeriesScope.THIS_ONLY,
            OccurrenceEdit(accountId = "plain"), listOf(card, plain), TODAY, NOW,
        ).upserts().single()

        assertTrue(written.settled)
    }

    @Test
    fun `GIVEN a marked installment WHEN its date arrives THEN no forecast changes`() {
        val item = parcel(1, LocalDate(2026, 12, 20))
        val january = month(2027, 1)
        val before = ledger(LocalDate(2026, 12, 19), item)
        val after = ledger(LocalDate(2026, 12, 20), item)

        assertEquals(before.forecastBalance("a"), after.forecastBalance("a"))
        assertEquals(before.forecastBalance("a", january), after.forecastBalance("a", january))
        assertEquals(
            before.monthSummary(january).forecastResultCents,
            after.monthSummary(january).forecastResultCents,
        )
    }
}
