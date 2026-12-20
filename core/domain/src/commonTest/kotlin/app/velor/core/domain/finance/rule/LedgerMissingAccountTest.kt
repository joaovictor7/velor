package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LedgerMissingAccountTest : BaseTest() {

    private val ledger = Ledger(
        accounts = listOf(account("a")),
        transactions = listOf(transaction("t1", accountId = "a"), transaction("t2", accountId = "ghost")),
        today = TODAY,
    )

    @Test
    fun `GIVEN a transaction of an account that is not in the ledger WHEN totaling THEN it is left out and no blank currency appears`() {
        val totals = ledger.countedTotals(ledger.transactions)

        assertEquals(listOf("BRL"), totals.map { it.currency })
        assertEquals(-1_000L, totals.single().cents)
    }

    @Test
    fun `GIVEN a transaction of an account that is not in the ledger WHEN listing what to resolve THEN no blank currency appears`() {
        assertEquals(listOf("BRL"), ledger.toResolveTotals().map { it.currency })
    }
}
