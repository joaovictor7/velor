package app.velor.core.domain.finance.rule

import kotlin.test.assertTrue
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class InstallmentSettlementTest : BaseTest() {

    private fun installment(
        id: String,
        month: Int,
        accountId: String = "a",
        autoSettle: Boolean = true,
        settled: Boolean = false,
    ) = transaction(
        id = id,
        date = LocalDate(2026, month, 20),
        accountId = accountId,
        installmentNumber = 1,
        seriesId = "s",
        autoSettle = autoSettle,
        settled = settled,
    )

    @Test
    fun `GIVEN an account WHEN turning the option on THEN it starts on day 1 of the current month`() {
        val updated = account().withInstallmentSettlement(TODAY, NOW)

        assertEquals(LocalDate(2026, 6, 1), updated.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the option on since April WHEN turning it off THEN settles the covered installments on day 1 of their month`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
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
            listOf(LocalDate(2026, 4, 20), LocalDate(2026, 6, 20)),
            change.settledInstallments.map { it.date.takeIf { _ -> it.settled } },
        )
    }

    @Test
    fun `GIVEN installments the option must not touch WHEN turning it off THEN leaves them out`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
        val transactions = listOf(
            installment("taken-off", 5, autoSettle = false),
            installment("already-paid", 5, settled = true),
            installment("other-account", 5, accountId = "b"),
            transaction("plain", date = LocalDate(2026, 5, 20)),
        )

        assertEquals(emptyList(), withoutInstallmentSettlement(acc, transactions, TODAY, NOW).settledInstallments)
    }

    @Test
    fun `GIVEN the option turned off WHEN reading statuses THEN the old months stay settled and the rest stays pending`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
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
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)
        val paid = installment("june", 6, settled = true)
        val pending = paid.markPending(ledger, NOW)

        assertEquals(false, pending.autoSettle)
        assertEquals(TransactionStatus.PENDING, Ledger(listOf(acc), listOf(pending), TODAY).status(pending))
    }

    @Test
    fun `GIVEN an installment the account does not settle WHEN marking it pending THEN it stays on the statement rule`() {
        val ledger = Ledger(listOf(account()), emptyList(), TODAY)
        val oldMonth = Ledger(listOf(account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)), emptyList(), TODAY)

        assertEquals(true, installment("june", 6, settled = true).markPending(ledger, NOW).autoSettle)
        assertEquals(true, installment("april", 4, settled = true).markPending(oldMonth, NOW).autoSettle)
    }

    @Test
    fun `GIVEN the option already on WHEN turning it on again THEN the start month does not move`() {
        val acc = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)

        assertEquals(acc, acc.withInstallmentSettlement(TODAY, NOW))
    }

    @Test
    fun `GIVEN a settled transaction WHEN marking it pending THEN the paid mark is cleared`() {
        val settled = transaction("t").copy(settled = true)

        val ledger = Ledger(listOf(account()), emptyList(), TODAY)
        assertFalse(settled.markPending(ledger, NOW).settled)
        assertEquals(true, settled.markPending(ledger, NOW).autoSettle)
    }

    private fun cardClosing(day: Int?) =
        account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = day)

    @Test
    fun `GIVEN the current statement still open WHEN turning the option off THEN only the closed months are paid`() {
        val items = listOf(installment("april", 4), installment("may", 5), installment("june", 6))

        val change = withoutInstallmentSettlement(cardClosing(20), items, TODAY, NOW)

        assertEquals(listOf("april", "may"), change.settledInstallments.map { it.id })
        val ledger = Ledger(listOf(change.account), items, TODAY)
        assertEquals(TransactionStatus.PENDING, ledger.status(items.last()))
    }

    @Test
    fun `GIVEN a payment made before the closing WHEN undoing it THEN it waits for the statement again`() {
        val acc = cardClosing(20)
        val paid = installment("june", 6, settled = true)

        val pending = paid.markPending(Ledger(listOf(acc), listOf(paid), TODAY), NOW)

        assertTrue(pending.autoSettle)
        assertTrue(Ledger(listOf(acc), listOf(pending), TODAY).awaitsStatement(pending))
        assertEquals(
            TransactionStatus.ON_STATEMENT,
            Ledger(listOf(acc), listOf(pending), LocalDate(2026, 6, 20)).status(pending),
        )
    }

    @Test
    fun `GIVEN a later closing day WHEN the current month had closed THEN it goes back to pending`() {
        val items = listOf(installment("june", 6))

        assertEquals(ClosingDayEffect.BACK_TO_PENDING, closingDayChangeEffect(cardClosing(10), items, 20, TODAY))
    }

    @Test
    fun `GIVEN an earlier closing day WHEN the current month was open THEN it becomes paid`() {
        val items = listOf(installment("june", 6))

        assertEquals(ClosingDayEffect.BECOMES_PAID, closingDayChangeEffect(cardClosing(20), items, 10, TODAY))
    }

    @Test
    fun `GIVEN a closing day change that moves nothing WHEN asking the effect THEN there is none`() {
        val june = listOf(installment("june", 6))
        val otherMonths = listOf(installment("may", 5), installment("july", 7))
        val byHand = listOf(installment("paid", 6, settled = true), installment("off", 6, autoSettle = false))

        assertNull(closingDayChangeEffect(cardClosing(20), june, 20, TODAY))
        assertNull(closingDayChangeEffect(cardClosing(20), june, 25, TODAY))
        assertNull(closingDayChangeEffect(cardClosing(null), june, 10, TODAY))
        assertNull(closingDayChangeEffect(cardClosing(10), otherMonths, 20, TODAY))
        assertNull(closingDayChangeEffect(cardClosing(10), byHand, 20, TODAY))
    }

    private val card = account(settleInstallmentsFrom = LocalDate(2026, 4, 1), statementClosingDay = 10)
    private val automatic = series().copy(autoSettle = true)

    @Test
    fun `GIVEN an installment taken off the statement WHEN asking the date THEN it is the closing of its month`() {
        val off = installment("june", 6, autoSettle = false)

        assertEquals(LocalDate(2026, 6, 10), offStatementDate(off, automatic, card))
        assertEquals(LocalDate(2026, 7, 10), offStatementDate(off.copy(onNextStatement = true), automatic, card))
    }

    @Test
    fun `GIVEN no statement valid for the installment WHEN asking the date THEN there is none`() {
        val off = installment("june", 6, autoSettle = false)

        assertNull(offStatementDate(installment("march", 3, autoSettle = false), automatic, card))
        assertNull(offStatementDate(off, automatic, card.copy(statementClosingDay = null)))
        assertNull(offStatementDate(off, automatic, account()))
        assertNull(offStatementDate(off, automatic, null))
    }

    @Test
    fun `GIVEN an entry that cannot go back to the statement WHEN asking the date THEN there is none`() {
        val off = installment("june", 6, autoSettle = false)

        assertNull(offStatementDate(off, automatic.copy(autoSettle = false), card))
        assertNull(offStatementDate(off, null, card))
        assertNull(offStatementDate(off.copy(settled = true), automatic, card))
        assertNull(offStatementDate(off.copy(installmentNumber = null), automatic, card))
        assertNull(offStatementDate(off.copy(installmentNumber = null, seriesId = null), null, card))
        assertNull(offStatementDate(installment("june", 6), automatic, card))
    }
}
