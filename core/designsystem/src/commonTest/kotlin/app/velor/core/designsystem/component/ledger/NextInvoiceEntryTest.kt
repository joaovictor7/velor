package app.velor.core.designsystem.component.ledger

import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.money.enums.MoneyType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class NextInvoiceEntryTest {
    private val entry = LedgerEntry(
        id = "1",
        kind = LedgerEntryKind.Expense,
        sigla = "ou",
        description = "Notebook",
        categoryName = "Outros",
        accountName = "Inter",
        counterAccountName = null,
        amountCents = -45990,
        signed = true,
        date = LocalDate(2026, 12, 28),
        status = LedgerEntryStatus.NextInvoice,
        installmentNumber = 4,
        installmentCount = 10,
        monthly = false,
        outOfCalc = false,
        canPay = false,
        simple = false,
        showAccount = true,
        statementMonth = 1,
    )

    @Test
    fun pendingOnTheNextStatementIsMutedAndNotPaid() {
        assertEquals(StatusType.NextInvoice, entry.statusType())
        assertEquals(MoneyType.Muted, entry.amountType())
        assertFalse(entry.isPaid)
    }

    @Test
    fun paidOnTheNextStatementStaysMutedAndIsPaid() {
        val paid = entry.copy(status = LedgerEntryStatus.NextInvoicePaid)
        assertEquals(StatusType.NextInvoicePaid, paid.statusType())
        assertEquals(MoneyType.Muted, paid.amountType())
        assertTrue(paid.isPaid)
    }

    @Test
    fun outOfTheCalculationsWinsOverTheStatement() {
        assertEquals(StatusType.OutOfCalc, entry.copy(outOfCalc = true).statusType())
    }

    @Test
    fun theCheckShowsOnlyOnPaidEntriesAndNeverOnABalanceAdjustment() {
        assertTrue(entry.copy(status = LedgerEntryStatus.Settled).showsPaidMark)
        assertTrue(entry.copy(status = LedgerEntryStatus.NextInvoicePaid).showsPaidMark)
        assertFalse(entry.copy(status = LedgerEntryStatus.Pending).showsPaidMark)
        assertFalse(entry.copy(status = LedgerEntryStatus.OnInvoice).showsPaidMark)
        assertFalse(
            entry.copy(kind = LedgerEntryKind.Adjustment, status = LedgerEntryStatus.Settled).showsPaidMark,
        )
    }
}
