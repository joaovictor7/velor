package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LastAccessTest {

    private fun ledger(vararg transactions: app.velor.core.domain.finance.model.FinancialTransaction) =
        Ledger(listOf(account(id = "a"), account(id = "off", includeInTotal = false)), transactions.toList(), TODAY)

    @Test
    fun `GIVEN more than five entries WHEN summarizing THEN keeps the latest five of the month without amounts`() {
        val entries = (1..7).map {
            transaction(id = "t$it", date = LocalDate(2026, 6, it), settledOn = TODAY).copy(description = "Item $it")
        }
        val snapshot = ledger(*entries.toTypedArray()).toLastAccess("u")

        assertEquals(listOf(7, 6, 5, 4, 3), snapshot.entries.map { it.day })
        assertEquals("Item 7", snapshot.entries.first().name)
        assertEquals("AC", snapshot.entries.first().sigla)
        assertEquals(YearMonth(2026, 6), snapshot.month)
        assertEquals(15, snapshot.today)
        assertEquals("u", snapshot.userId)
    }

    @Test
    fun `GIVEN spending on some days WHEN summarizing THEN each day is a share of the highest one`() {
        val snapshot = ledger(
            transaction(id = "t1", date = LocalDate(2026, 6, 2), amountCents = -4_000L, settledOn = TODAY),
            transaction(id = "t2", date = LocalDate(2026, 6, 3), amountCents = -1_000L, settledOn = TODAY),
            transaction(id = "t3", date = LocalDate(2026, 6, 3), amountCents = -1_000L, settledOn = TODAY),
        ).toLastAccess("u")

        assertEquals(30, snapshot.spendingShares.size)
        assertEquals(100, snapshot.spendingShares[1])
        assertEquals(50, snapshot.spendingShares[2])
        assertEquals(0, snapshot.spendingShares[0])
    }

    @Test
    fun `GIVEN pending income and an account outside the total WHEN summarizing THEN only confirmed spending counts`() {
        val snapshot = ledger(
            transaction(id = "pending", date = LocalDate(2026, 6, 4), amountCents = -9_000L),
            transaction(id = "off", date = LocalDate(2026, 6, 5), amountCents = -9_000L, accountId = "off", settledOn = TODAY),
            transaction(
                id = "income", type = TransactionType.INCOME, amountCents = 5_000L, date = LocalDate(2026, 6, 6),
                settledOn = TODAY,
            ),
        ).toLastAccess("u")

        assertEquals(List(30) { 0 }, snapshot.spendingShares)
        assertEquals(TransactionType.INCOME, snapshot.entries.first().type)
    }

    @Test
    fun `GIVEN a transfer WHEN summarizing THEN the entry keeps its own type`() {
        val snapshot = ledger(
            transaction(
                id = "transfer", type = TransactionType.TRANSFER, amountCents = -5_000L, counterAccountId = "off",
                settledOn = TODAY,
            ),
            transaction(id = "expense", date = LocalDate(2026, 6, 1), settledOn = TODAY),
        ).toLastAccess("u")

        assertEquals(listOf(TransactionType.TRANSFER, TransactionType.EXPENSE), snapshot.entries.map { it.type })
    }

    @Test
    fun `GIVEN a snapshot of another month WHEN shown THEN today is not highlighted`() {
        val snapshot = ledger().toLastAccess("u")

        assertEquals(15, snapshot.forMonth(YearMonth(2026, 6)).today)
        assertNull(snapshot.forMonth(YearMonth(2026, 7)).today)
    }
}
