package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesFromScreensTest {

    private fun series(accountId: String) = TransactionSeries(
        id = "s",
        kind = SeriesKind.MONTHLY,
        description = "",
        accountId = accountId,
        categoryId = "c",
        amountCents = -1_000L,
        currency = "BRL",
        startDate = TODAY,
        dayOfMonth = 15,
        createdAt = NOW,
        updatedAt = NOW,
    )

    @Test
    fun `GIVEN an account with no transactions WHEN a series points at it THEN it cannot be deleted`() {
        assertTrue(canDeleteAccount("a", hasTransactions = false, series = emptyList()))
        assertFalse(canDeleteAccount("a", hasTransactions = true, series = emptyList()))
        assertFalse(canDeleteAccount("a", hasTransactions = false, series = listOf(series("a"))))
        assertTrue(canDeleteAccount("a", hasTransactions = false, series = listOf(series("b"))))
    }

    @Test
    fun `GIVEN transactions of an account WHEN listing its month THEN the marked ones are left to the group`() {
        val own = transaction("own", date = LocalDate(2026, 6, 3))
        val newer = transaction("newer", date = LocalDate(2026, 6, 9))
        val incoming = transaction("incoming", date = LocalDate(2026, 6, 5), accountId = "b", counterAccountId = "a")
        val marked = transaction(
            "marked", date = LocalDate(2026, 5, 20), seriesId = "s", installmentNumber = 1, onNextStatement = true,
        )
        val other = transaction("other", date = LocalDate(2026, 6, 4), accountId = "b")
        val ledger = Ledger(listOf(account("a"), account("b")), listOf(own, newer, incoming, marked, other), TODAY)

        val ids = ledger.accountMonthEntries("a", LocalDate(2026, 6, 1).yearMonth).map(FinancialTransaction::id)

        assertEquals(listOf("newer", "incoming", "own"), ids)
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN scoping the filter THEN only the principal flow accounts stay`() {
        val ledger = Ledger(
            listOf(account("a"), account("usd", currency = "USD"), account("off", includeInTotal = false)),
            emptyList(),
            TODAY,
        )

        val scoped = ledger.scopedInsightsFilter(InsightsFilter(accountIds = setOf("a", "usd", "off", "ghost")))

        assertEquals(setOf("a"), scoped.accountIds)
        assertEquals(listOf("a"), ledger.insightsAccounts.map { it.id })
        assertTrue(ledger.hasOtherFlowCurrencies(DateRange(TODAY, TODAY)))
    }

    @Test
    fun `GIVEN a future installment WHEN asking if it follows the statement THEN it does unlike the ledger rule`() {
        val account = account(settleInstallmentsFrom = LocalDate(2026, 1, 1))
        val future = transaction("t", date = LocalDate(2026, 9, 10), seriesId = "s", installmentNumber = 4)
        val ledger = Ledger(listOf(account), listOf(future), TODAY)

        assertTrue(followsStatement(account, future, paidByHand = false))
        assertEquals(EntryState.PENDING, ledger.outcomeOf(future).state)
    }

    @Test
    fun `GIVEN an account without the option WHEN asking if it follows the statement THEN only the mark counts`() {
        val plain = account()
        val unmarked = transaction("t", seriesId = "s", installmentNumber = 1)
        val marked = unmarked.copy(onNextStatement = true)

        assertFalse(followsStatement(plain, unmarked, paidByHand = false))
        assertTrue(followsStatement(plain, marked, paidByHand = false))
    }

    @Test
    fun `GIVEN a monthly series WHEN asking for the statement position THEN there is none`() {
        val monthly = series("a")
        val entry = transaction("t", seriesId = "s")

        assertNull(statementPositionOf(monthly, listOf(entry), entry, account(), NOW))
    }
}
