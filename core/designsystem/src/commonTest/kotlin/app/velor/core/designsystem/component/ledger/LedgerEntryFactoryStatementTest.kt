package app.velor.core.designsystem.component.ledger

import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class LedgerEntryFactoryStatementTest {

    private val now = Instant.fromEpochSeconds(1_700_000_000)
    private val purchase = LocalDate(2026, 12, 28)

    private val account = FinancialAccount(
        id = "card",
        name = "Card",
        sigla = "CA",
        kind = AccountKind.CHECKING,
        openingBalanceCents = 0L,
        openingDate = LocalDate(2026, 1, 1),
        createdAt = now,
        updatedAt = now,
    )

    private fun installment(
        date: LocalDate = purchase,
        settled: Boolean = false,
        onNextStatement: Boolean = true,
    ) = FinancialTransaction(
        id = "i",
        type = TransactionType.EXPENSE,
        amountCents = -10_000L,
        date = date,
        settled = settled,
        accountId = "card",
        seriesId = "s",
        installmentNumber = 1,
        onNextStatement = onNextStatement,
        createdAt = now,
        updatedAt = now,
    )

    private fun entry(
        transaction: FinancialTransaction,
        today: LocalDate,
        shownMonth: YearMonth? = null,
        card: FinancialAccount = account,
    ): LedgerEntry {
        val ledger = Ledger(listOf(card), listOf(transaction), today)
        val factory = if (shownMonth == null) {
            LedgerEntryFactory(ledger, emptyList(), emptyList())
        } else {
            LedgerEntryFactory(ledger, emptyList(), emptyList(), shownMonth = shownMonth)
        }
        return factory.create(transaction)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN seen in the purchase month THEN it is payable on the next invoice`() {
        val entry = entry(installment(), today = LocalDate(2026, 12, 29))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(1, entry.statementMonth)
        assertTrue(entry.canPay)
        assertFalse(entry.dueToday)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN it is the purchase day THEN it is on the next invoice`() {
        val entry = entry(installment(), today = purchase)

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertTrue(entry.canPay)
        assertFalse(entry.dueToday)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN the last day of the purchase month THEN it is still on the next invoice`() {
        val entry = entry(installment(), today = LocalDate(2026, 12, 31))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(1, entry.statementMonth)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN the first day of its statement month THEN it is pending and payable`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 1))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.canPay)
        assertNull(entry.statementMonth)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN the last day of its statement month THEN it is pending and not due today`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 31))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.canPay)
        assertFalse(entry.dueToday)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN its statement month is over THEN it is overdue and payable`() {
        val entry = entry(installment(), today = LocalDate(2027, 2, 1))

        assertEquals(LedgerEntryStatus.Overdue, entry.status)
        assertTrue(entry.canPay)
        assertNull(entry.statementMonth)
    }

    @Test
    fun `GIVEN a paid marked installment WHEN seen in the purchase month THEN it stays paid on the next invoice`() {
        val entry = entry(installment(settled = true), today = LocalDate(2026, 12, 29))

        assertEquals(LedgerEntryStatus.NextInvoicePaid, entry.status)
        assertEquals(1, entry.statementMonth)
        assertFalse(entry.canPay)
    }

    @Test
    fun `GIVEN a paid marked installment WHEN its statement month starts THEN it is settled`() {
        val entry = entry(installment(settled = true), today = LocalDate(2027, 1, 1))

        assertEquals(LedgerEntryStatus.Settled, entry.status)
        assertNull(entry.statementMonth)
    }

    @Test
    fun `GIVEN a paid marked installment WHEN the open month is the purchase one THEN it is on the next invoice`() {
        val entry = entry(
            installment(settled = true),
            today = LocalDate(2027, 1, 5),
            shownMonth = YearMonth(2026, 12),
        )

        assertEquals(LedgerEntryStatus.NextInvoicePaid, entry.status)
        assertEquals(1, entry.statementMonth)
    }

    @Test
    fun `GIVEN a pending marked installment WHEN the open month is the purchase one THEN it is on the next invoice`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 5), shownMonth = YearMonth(2026, 12))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment past its statement month WHEN the open month is the purchase one THEN it stays on the next invoice`() {
        val entry = entry(installment(), today = LocalDate(2027, 3, 1), shownMonth = YearMonth(2026, 12))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(1, entry.statementMonth)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment past its statement month WHEN the open month is the statement one THEN it is overdue`() {
        val entry = entry(installment(), today = LocalDate(2027, 3, 1), shownMonth = YearMonth(2027, 1))

        assertEquals(LedgerEntryStatus.Overdue, entry.status)
        assertNull(entry.statementMonth)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a paid marked installment past its statement month WHEN the open month is the purchase one THEN it stays on the next invoice`() {
        val entry = entry(
            installment(settled = true),
            today = LocalDate(2027, 3, 1),
            shownMonth = YearMonth(2026, 12),
        )

        assertEquals(LedgerEntryStatus.NextInvoicePaid, entry.status)
    }

    @Test
    fun `GIVEN a marked installment WHEN the open month is the statement month THEN it is pending`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 10), shownMonth = YearMonth(2027, 1))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment of a later month WHEN the open month is before the statement THEN it is on the next invoice`() {
        val entry = entry(installment(date = LocalDate(2027, 2, 28)), today = LocalDate(2027, 2, 10))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(3, entry.statementMonth)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment WHEN mid year THEN the statement month is the next number`() {
        val entry = entry(installment(date = LocalDate(2026, 6, 20)), today = LocalDate(2026, 6, 21))

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(7, entry.statementMonth)
    }

    @Test
    fun `GIVEN an unmarked pending installment WHEN its date has passed THEN it is overdue`() {
        val entry = entry(installment(onNextStatement = false), today = LocalDate(2026, 12, 29))

        assertEquals(LedgerEntryStatus.Overdue, entry.status)
        assertTrue(entry.canPay)
        assertNull(entry.statementMonth)
    }

    @Test
    fun `GIVEN an unmarked pending installment WHEN its date is today THEN it is due today`() {
        val entry = entry(installment(onNextStatement = false), today = purchase)

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.dueToday)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN an unmarked pending installment in the future WHEN seen THEN it is pending and payable`() {
        val entry = entry(installment(onNextStatement = false), today = LocalDate(2026, 12, 20))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment dated today WHEN the open month is its statement month THEN it is not due today`() {
        val entry = entry(installment(), today = purchase, shownMonth = YearMonth(2027, 1))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertFalse(entry.dueToday)
    }

    @Test
    fun `GIVEN a marked installment WHEN today is before the statement month THEN that open month has a pay circle`() {
        val entry = entry(installment(), today = LocalDate(2026, 12, 29), shownMonth = YearMonth(2027, 1))

        assertEquals(LedgerEntryStatus.Pending, entry.status)
        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment WHEN today is in its statement month THEN it has the pay circle`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 1), shownMonth = YearMonth(2027, 1))

        assertTrue(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment the statement settles WHEN in its month THEN it is on the invoice`() {
        val card = account.copy(settleInstallmentsFrom = LocalDate(2026, 12, 1), statementClosingDay = 31)

        val entry = entry(installment(), today = LocalDate(2027, 1, 31), card = card)

        assertEquals(LedgerEntryStatus.OnInvoice, entry.status)
        assertNull(entry.statementMonth)
        assertFalse(entry.canPay)
    }

    @Test
    fun `GIVEN a marked installment the statement settles WHEN seen in the purchase month THEN it is paid next`() {
        val card = account.copy(settleInstallmentsFrom = LocalDate(2026, 12, 1), statementClosingDay = 31)

        val entry = entry(
            installment(),
            today = LocalDate(2027, 1, 31),
            shownMonth = YearMonth(2026, 12),
            card = card,
        )

        assertEquals(LedgerEntryStatus.NextInvoicePaid, entry.status)
        assertEquals(1, entry.statementMonth)
        assertFalse(entry.canPay)
    }

    private val card = account.copy(settleInstallmentsFrom = LocalDate(2026, 12, 1), statementClosingDay = 31)

    @Test
    fun `GIVEN an installment of the statement WHEN the eve of the closing THEN it awaits the statement`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 30), card = card)

        assertEquals(LedgerEntryStatus.AwaitingStatement, entry.status)
        assertEquals(StatusType.AwaitingStatement, entry.statusType())
        assertEquals(StatusType.OutOfCalc, entry.copy(outOfCalc = true).statusType())
    }

    @Test
    fun `GIVEN an installment of the statement WHEN the closing day arrives THEN it is on the invoice`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 31), card = card)

        assertEquals(LedgerEntryStatus.OnInvoice, entry.status)
        assertEquals(StatusType.OnInvoice, entry.statusType())
    }

    @Test
    fun `GIVEN an awaiting installment WHEN seen in the purchase month THEN it is on the next invoice`() {
        val entry = entry(installment(), today = LocalDate(2027, 1, 1), shownMonth = YearMonth(2026, 12), card = card)

        assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
        assertEquals(1, entry.statementMonth)
    }

    @Test
    fun `GIVEN an installment paid by hand WHEN before the closing THEN it is settled and not awaiting`() {
        val entry = entry(
            installment(settled = true, onNextStatement = false, date = LocalDate(2027, 1, 10)),
            today = LocalDate(2027, 1, 15),
            card = card,
        )

        assertEquals(LedgerEntryStatus.Settled, entry.status)
    }
}
