package app.velor.feature.transactions.presentation.mapper

import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryKind
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class DetailStatusesTest {

    private fun entry(
        status: LedgerEntryStatus,
        outOfCalc: Boolean = false,
        kind: LedgerEntryKind = LedgerEntryKind.Expense,
    ) = LedgerEntry(
        id = "1",
        kind = kind,
        sigla = "NU",
        description = "Mercado",
        categoryName = null,
        accountName = "Nubank",
        counterAccountName = null,
        amountCents = -1_000L,
        signed = true,
        date = LocalDate(2026, 6, 15),
        status = status,
        installmentNumber = null,
        installmentCount = null,
        monthly = false,
        outOfCalc = outOfCalc,
        canPay = false,
        simple = false,
        showAccount = false,
    )

    @Test
    fun `GIVEN a paid entry outside the calculations WHEN reading the statuses THEN it shows paid and outside`() {
        val statuses = entry(LedgerEntryStatus.Settled, outOfCalc = true).detailStatuses()

        assertEquals(listOf(StatusType.Paid, StatusType.OutOfCalc), statuses)
    }

    @Test
    fun `GIVEN a pending entry outside the calculations WHEN reading the statuses THEN it shows pending and outside`() {
        val statuses = entry(LedgerEntryStatus.Pending, outOfCalc = true).detailStatuses()

        assertEquals(listOf(StatusType.Pending, StatusType.OutOfCalc), statuses)
    }

    @Test
    fun `GIVEN a received income outside the calculations WHEN reading the statuses THEN it shows received and outside`() {
        val statuses =
            entry(LedgerEntryStatus.Settled, outOfCalc = true, kind = LedgerEntryKind.Income).detailStatuses()

        assertEquals(listOf(StatusType.Received, StatusType.OutOfCalc), statuses)
    }

    @Test
    fun `GIVEN an entry that counts WHEN reading the statuses THEN there is only the payment status`() {
        assertEquals(listOf(StatusType.Paid), entry(LedgerEntryStatus.Settled).detailStatuses())
        assertEquals(listOf(StatusType.Overdue), entry(LedgerEntryStatus.Overdue).detailStatuses())
    }

    @Test
    fun `GIVEN an entry dated today WHEN reading the statuses THEN income is expected and expense is due`() {
        val expense = entry(LedgerEntryStatus.Pending).copy(dueToday = true)
        val income = entry(LedgerEntryStatus.Pending, kind = LedgerEntryKind.Income).copy(dueToday = true)

        assertEquals(listOf(StatusType.DueToday), expense.detailStatuses())
        assertEquals(listOf(StatusType.ReceivableToday), income.detailStatuses())
    }
}
