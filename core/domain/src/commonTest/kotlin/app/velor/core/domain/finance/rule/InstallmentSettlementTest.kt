package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InstallmentSettlementTest : BaseTest() {

    private fun installment(
        id: String,
        month: Int,
        accountId: String = "a",
        autoSettle: Boolean = true,
        settledOn: LocalDate? = null,
    ) = transaction(
        id = id,
        date = LocalDate(2026, month, 20),
        accountId = accountId,
        installmentNumber = 1,
        seriesId = "s",
        autoSettle = autoSettle,
        settledOn = settledOn,
    )

    @Test
    fun `GIVEN an account WHEN turning the option on THEN it starts on day 1 of the current month`() {
        val updated = account().withInstallmentSettlement(TODAY, NOW)

        assertEquals(LocalDate(2026, 6, 1), updated.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the option on since April WHEN turning it off THEN settles the covered installments on day 1 of their month`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1))
        val transactions = listOf(
            installment("march", 3),
            installment("april", 4),
            installment("june", 6),
            installment("july", 7),
        )

        val change = withoutInstallmentSettlement(acc, transactions, TODAY, NOW)

        assertNull(change.account.settleInstallmentsFrom)
        assertEquals(listOf("april", "june"), change.settledInstallments.map(FinancialTransaction::id))
        assertEquals(
            listOf(LocalDate(2026, 4, 1), LocalDate(2026, 6, 1)),
            change.settledInstallments.map { it.settledOn },
        )
    }

    @Test
    fun `GIVEN installments the option must not touch WHEN turning it off THEN leaves them out`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1))
        val transactions = listOf(
            installment("taken-off", 5, autoSettle = false),
            installment("already-paid", 5, settledOn = LocalDate(2026, 5, 3)),
            installment("other-account", 5, accountId = "b"),
            transaction("plain", date = LocalDate(2026, 5, 20)),
        )

        assertEquals(emptyList(), withoutInstallmentSettlement(acc, transactions, TODAY, NOW).settledInstallments)
    }

    @Test
    fun `GIVEN the option turned off WHEN reading statuses THEN the old months stay settled and the rest stays pending`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1))
        val transactions = listOf(installment("march", 3), installment("april", 4), installment("july", 7))

        val change = withoutInstallmentSettlement(acc, transactions, TODAY, NOW)
        val settled = change.settledInstallments.associateBy { it.id }
        val ledger = Ledger(listOf(change.account), transactions.map { settled[it.id] ?: it }, TODAY)

        assertEquals(TransactionStatus.SETTLED, ledger.status(ledger.transactions.first { it.id == "april" }))
        assertEquals(TransactionStatus.PENDING, ledger.status(ledger.transactions.first { it.id == "march" }))
        assertEquals(TransactionStatus.PENDING, ledger.status(ledger.transactions.first { it.id == "july" }))
    }

    @Test
    fun `GIVEN an installment on the statement WHEN marking it pending THEN it leaves the statement for good`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1))
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)
        val paid = installment("june", 6, settledOn = LocalDate(2026, 6, 3))
        val pending = paid.markPending(ledger, NOW)

        assertEquals(false, pending.autoSettle)
        assertEquals(TransactionStatus.PENDING, Ledger(listOf(acc), listOf(pending), TODAY).status(pending))
    }

    @Test
    fun `GIVEN an installment the account does not settle WHEN marking it pending THEN it stays on the statement rule`() {
        val ledger = Ledger(listOf(account()), emptyList(), TODAY)
        val oldMonth = Ledger(listOf(account(settleInstallmentsFrom = LocalDate(2026, 6, 1))), emptyList(), TODAY)

        assertEquals(true, installment("june", 6, settledOn = LocalDate(2026, 6, 3)).markPending(ledger, NOW).autoSettle)
        assertEquals(true, installment("april", 4, settledOn = LocalDate(2026, 4, 3)).markPending(oldMonth, NOW).autoSettle)
    }

    @Test
    fun `GIVEN the option already on WHEN turning it on again THEN the start month does not move`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1))

        assertEquals(acc, acc.withInstallmentSettlement(TODAY, NOW))
    }

    @Test
    fun `GIVEN a pending transaction WHEN marking it settled and pending again THEN the payment date is set and cleared`() {
        val settled = transaction("t").markSettled(LocalDate(2026, 6, 3), NOW)

        assertEquals(LocalDate(2026, 6, 3), settled.settledOn)
        val ledger = Ledger(listOf(account()), emptyList(), TODAY)
        assertNull(settled.markPending(ledger, NOW).settledOn)
        assertEquals(true, settled.markPending(ledger, NOW).autoSettle)
    }
}
