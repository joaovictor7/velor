package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountWeightsTest : BaseTest() {

    private fun ledger(
        accounts: List<app.velor.core.domain.finance.model.FinancialAccount>,
        vararg entries: app.velor.core.domain.finance.model.FinancialTransaction,
    ) =
        Ledger(accounts, entries.toList(), TODAY)

    @Test
    fun `GIVEN two accounts WHEN weighing THEN the shares follow the balances and add up to 100`() {
        val shares = ledger(listOf(account("a", 7_500L), account("b", 2_500L))).accountShares()

        assertEquals(75, shares.getValue("a").percent)
        assertEquals(25, shares.getValue("b").percent)
        assertEquals(0.75f, shares.getValue("a").fraction)
    }

    @Test
    fun `GIVEN a zero and a negative balance WHEN weighing THEN zero weighs nothing and the debt has no weight`() {
        val shares = ledger(
            listOf(account("a", 10_000L), account("zero", 0L), account("debt", -5_000L)),
        ).accountShares()

        assertEquals(100, shares.getValue("a").percent)
        assertEquals(0, shares.getValue("zero").percent)
        assertNull(shares["debt"])
    }

    @Test
    fun `GIVEN no positive balance WHEN weighing THEN nobody has a weight`() {
        val shares = ledger(listOf(account("a", 0L), account("b", -100L))).accountShares()

        assertTrue(shares.isEmpty())
    }

    @Test
    fun `GIVEN an account outside the total or archived WHEN weighing THEN it has no weight and does not move the base`() {
        val shares = ledger(
            listOf(
                account("a", 1_000L),
                account("off", 9_000L, includeInTotal = false),
                account("old", 9_000L, archived = true),
            ),
        ).accountShares()

        assertEquals(setOf("a"), shares.keys)
        assertEquals(100, shares.getValue("a").percent)
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN weighing THEN each currency adds up to 100 on its own`() {
        val shares = ledger(
            listOf(
                account("a", 7_500L),
                account("b", 2_500L),
                account("usd1", 1_000L, currency = "USD"),
                account("usd2", 3_000L, currency = "USD"),
            ),
        ).accountShares()

        assertEquals(setOf("a", "b", "usd1", "usd2"), shares.keys)
        assertEquals(75, shares.getValue("a").percent)
        assertEquals(25, shares.getValue("b").percent)
        assertEquals(25, shares.getValue("usd1").percent)
        assertEquals(75, shares.getValue("usd2").percent)
    }

    @Test
    fun `GIVEN a lone account in another currency WHEN weighing THEN it weighs all of its currency`() {
        val shares = ledger(listOf(account("a", 1_000L), account("usd", 9_000L, currency = "USD"))).accountShares()

        assertEquals(100, shares.getValue("usd").percent)
        assertEquals(100, shares.getValue("a").percent)
    }

    @Test
    fun `GIVEN a tiny balance beside a big one WHEN weighing THEN it reads as under one percent`() {
        val shares = ledger(listOf(account("big", 100_000L), account("tiny", 10L))).accountShares()

        assertTrue(shares.getValue("tiny").belowOnePercent)
        assertFalse(shares.getValue("big").belowOnePercent)
    }

    @Test
    fun `GIVEN pending entries WHEN reading the change THEN it is the forecast minus the balance`() {
        val subject = ledger(
            listOf(account("a", 10_000L)),
            transaction("t", amountCents = -2_000L, date = LocalDate(2026, 6, 20)),
            transaction("later", amountCents = -9_000L, date = LocalDate(2026, 7, 2)),
        )

        assertEquals(-2_000L, subject.forecastChange("a"))
        assertEquals(-2_000L, subject.totalForecastChange())
    }

    @Test
    fun `GIVEN a new account with nothing scheduled WHEN reading the change THEN there is no trend`() {
        val subject = ledger(listOf(account("a", 10_000L)))

        assertNull(subject.forecastChange("a"))
        assertNull(subject.totalForecastChange())
    }

    @Test
    fun `GIVEN an archived or unknown account WHEN reading the change THEN there is no trend`() {
        val subject = ledger(
            listOf(account("old", 10_000L, archived = true)),
            transaction("t", amountCents = -2_000L, accountId = "old", date = LocalDate(2026, 6, 20)),
        )

        assertNull(subject.forecastChange("old"))
        assertNull(subject.forecastChange("missing"))
    }

    @Test
    fun `GIVEN a transfer pending WHEN reading the change THEN each side moves by its own effect`() {
        val subject = ledger(
            listOf(account("a", 10_000L), account("b", 0L)),
            transaction(
                "x",
                type = app.velor.core.domain.finance.model.TransactionType.TRANSFER,
                amountCents = -3_000L,
                counterAccountId = "b",
                date = LocalDate(2026, 6, 20),
            ),
        )

        assertEquals(-3_000L, subject.forecastChange("a"))
        assertEquals(3_000L, subject.forecastChange("b"))
        assertNull(subject.totalForecastChange())
    }
}
