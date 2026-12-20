package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryOutcomeTest {

    private fun ledger(vararg transactions: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(listOf(account(settleInstallmentsFrom = LocalDate(2026, 1, 1))), transactions.toList(), TODAY)

    @Test
    fun `GIVEN a paid entry WHEN reading the outcome THEN it is paid and not payable`() {
        val paid = transaction("t", date = TODAY, settledOn = TODAY)

        val outcome = ledger(paid).outcomeOf(paid)

        assertEquals(EntryState.PAID, outcome.state)
        assertFalse(outcome.canPay)
        assertNull(outcome.due)
    }

    @Test
    fun `GIVEN a pending entry dated today WHEN reading the outcome THEN it is due today and payable from the list`() {
        val pending = transaction("t", date = TODAY)

        val outcome = ledger(pending).outcomeOf(pending)

        assertEquals(EntryState.PENDING, outcome.state)
        assertEquals(EntryDue.TODAY, outcome.due)
        assertTrue(outcome.dueToday)
        assertTrue(outcome.canPayFromList)
    }

    @Test
    fun `GIVEN a pending entry in the past WHEN reading the outcome THEN it is overdue`() {
        val late = transaction("t", date = LocalDate(2026, 6, 1))

        val outcome = ledger(late).outcomeOf(late)

        assertEquals(EntryState.OVERDUE, outcome.state)
        assertEquals(EntryDue.OVERDUE, outcome.due)
        assertFalse(outcome.dueToday)
        assertTrue(outcome.canPayFromList)
    }

    @Test
    fun `GIVEN a future installment WHEN reading the outcome THEN only the detail pays it ahead`() {
        val installment = transaction("t", date = LocalDate(2026, 8, 10), seriesId = "s", installmentNumber = 3)
            .copy(autoSettle = false)

        val outcome = ledger(installment).outcomeOf(installment)

        assertEquals(EntryState.PENDING, outcome.state)
        assertEquals(EntryDue.UPCOMING, outcome.due)
        assertFalse(outcome.canPayFromList)
        assertTrue(outcome.canPayAhead)
        assertTrue(outcome.canPay)
    }

    @Test
    fun `GIVEN a future simple entry WHEN reading the outcome THEN nothing pays it`() {
        val future = transaction("t", date = LocalDate(2026, 8, 10))

        assertFalse(ledger(future).outcomeOf(future).canPay)
    }

    @Test
    fun `GIVEN an installment on the next statement WHEN the list shows an earlier month THEN it counts later`() {
        val marked = transaction(
            "t",
            date = LocalDate(2026, 6, 10),
            seriesId = "s",
            installmentNumber = 1,
            onNextStatement = true,
        ).copy(autoSettle = false)
        val ledger = ledger(marked)

        val shownEarlier = ledger.outcomeOf(marked)
        val shownInStatementMonth = ledger.outcomeOf(marked, LocalDate(2026, 7, 1).yearMonth)

        assertTrue(shownEarlier.countsLater)
        assertEquals(EntryDue.STATEMENT, shownEarlier.due)
        assertFalse(shownEarlier.canPayFromList)
        assertTrue(shownEarlier.canPayAhead)
        assertFalse(shownInStatementMonth.countsLater)
    }

    @Test
    fun `GIVEN a balance adjustment WHEN reading the outcome THEN the list does not offer payment`() {
        val adjustment = transaction("t", type = TransactionType.ADJUSTMENT, date = TODAY)

        assertFalse(ledger(adjustment).outcomeOf(adjustment).canPayFromList)
    }

    @Test
    fun `GIVEN an installment the account settles WHEN reading the outcome THEN it is on the statement`() {
        val installment = transaction("t", date = LocalDate(2026, 6, 1), seriesId = "s", installmentNumber = 1)

        val outcome = ledger(installment).outcomeOf(installment)

        assertEquals(EntryState.ON_STATEMENT, outcome.state)
        assertNull(outcome.due)
    }
}
