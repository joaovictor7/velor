package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class MultiCurrencyLedgerTest : BaseTest() {

    private val paidDay = LocalDate(2026, 6, 2)
    private val reais = account("brl", 100_000L)
    private val dollars = account("usd", 5_000L, currency = "USD")
    private val euros = account("eur", 2_000L, currency = "EUR")

    private fun ledger(
        vararg entries: app.velor.core.domain.finance.model.FinancialTransaction,
        accounts: List<app.velor.core.domain.finance.model.FinancialAccount> = listOf(reais, dollars, euros),
        principal: String = "BRL",
    ) = Ledger(accounts, entries.toList(), TODAY, principal)

    private fun income(id: String, cents: Long, settled: Boolean) = transaction(
        id,
        type = TransactionType.INCOME,
        amountCents = cents,
        accountId = "usd",
        settled = settled,
    )

    private fun transfer(counterAmount: Long?) = transaction(
        "tr",
        type = TransactionType.TRANSFER,
        amountCents = -3_000L,
        accountId = "brl",
        counterAccountId = "usd",
        counterAmountCents = counterAmount,
        settled = true,
    )

    @Test
    fun `GIVEN a transfer with a destination amount WHEN computing balances THEN the destination gets that amount`() {
        val subject = ledger(transfer(counterAmount = 700L))

        assertEquals(97_000L, subject.balance("brl"))
        assertEquals(5_700L, subject.balance("usd"))
    }

    @Test
    fun `GIVEN a transfer without a destination amount WHEN computing balances THEN it gets the same amount`() {
        val subject = ledger(transfer(counterAmount = null))

        assertEquals(97_000L, subject.balance("brl"))
        assertEquals(8_000L, subject.balance("usd"))
    }

    @Test
    fun `GIVEN a transfer with a destination amount WHEN removing it THEN each side gives back its own amount`() {
        val subject = ledger(transfer(counterAmount = 700L))

        assertEquals(100_000L, subject.balanceWithout("brl", "tr"))
        assertEquals(5_000L, subject.balanceWithout("usd", "tr"))
    }

    @Test
    fun `GIVEN a pending transfer with a destination amount WHEN forecasting THEN the destination forecast uses it`() {
        val pending = transfer(counterAmount = 700L).copy(settled = false, date = LocalDate(2026, 6, 20))
        val subject = ledger(pending)

        assertEquals(97_000L, subject.forecastBalance("brl"))
        assertEquals(5_700L, subject.forecastBalance("usd"))
    }

    @Test
    fun `GIVEN accounts in three currencies WHEN totalling THEN only the principal enters the total`() {
        val subject = ledger()

        assertEquals(100_000L, subject.totalBalance())
        assertEquals(100_000L, subject.totalForecast())
        assertEquals(5_000L, subject.totalBalance("USD"))
    }

    @Test
    fun `GIVEN another principal currency WHEN totalling THEN the total follows it`() {
        val subject = ledger(principal = "USD")

        assertEquals(5_000L, subject.totalBalance())
        assertEquals(listOf("BRL", "EUR"), subject.otherCurrencies())
    }

    @Test
    fun `GIVEN other currencies WHEN totalling them THEN each has one total and archived or excluded ones stay out`() {
        val subject = ledger(
            transaction("later", accountId = "usd", amountCents = -400L, date = LocalDate(2026, 6, 20)),
            accounts = listOf(
                reais,
                dollars,
                account("usd2", 1_000L, currency = "USD"),
                euros,
                account("old", 9_000L, currency = "GBP", archived = true),
                account("out", 9_000L, currency = "CAD", includeInTotal = false),
            ),
        )

        assertEquals(
            listOf(CurrencyTotal("EUR", 2_000L, 2_000L), CurrencyTotal("USD", 6_000L, 5_600L)),
            subject.otherCurrencyTotals(),
        )
    }

    @Test
    fun `GIVEN entries in two currencies WHEN summarizing the month THEN only the principal counts`() {
        val subject = ledger(
            transaction("brl", amountCents = -1_000L, accountId = "brl", settled = true),
            transaction("usd", amountCents = -9_000L, accountId = "usd", settled = true),
            income("usdIn", 4_000L, settled = true),
        )

        assertEquals(MonthSummary(0L, 1_000L, 0L, 0L), subject.monthSummary())
        assertEquals(MonthSummary(4_000L, 9_000L, 0L, 0L), subject.monthSummary(currency = "USD"))
        assertEquals(1_000L, subject.monthSummary().expenseCents)
    }

    @Test
    fun `GIVEN a foreign pending expense WHEN reading the pace THEN free per day and average ignore it`() {
        val base = ledger(transaction("brl", amountCents = -1_000L, accountId = "brl", settled = true))
        val withForeign = ledger(
            transaction("brl", amountCents = -1_000L, accountId = "brl", settled = true),
            transaction("usd", amountCents = -900_000L, accountId = "usd", settled = true),
            transaction("usdLater", amountCents = -900_000L, accountId = "usd", date = LocalDate(2026, 6, 25)),
        )

        assertEquals(base.freePerDay(), withForeign.freePerDay())
        assertEquals(base.averageSpendPerDay(), withForeign.averageSpendPerDay())
        assertEquals(base.dailySpendingShares(), withForeign.dailySpendingShares())
    }

    @Test
    fun `GIVEN a day with several currencies WHEN totalling the day THEN there is one total per currency`() {
        val entries = listOf(
            transaction("a", amountCents = -1_000L, accountId = "brl"),
            transaction("b", amountCents = -500L, accountId = "brl"),
            transaction("c", amountCents = -300L, accountId = "usd"),
            transaction("d", amountCents = -200L, accountId = "eur"),
            transaction("e", amountCents = -800L, accountId = "usd", excludedFromTotals = true),
        )
        val day = StatementDay(TODAY, entries)

        assertEquals(
            listOf(CurrencyAmount("BRL", -1_500L), CurrencyAmount("EUR", -200L), CurrencyAmount("USD", -300L)),
            ledger().dayTotals(day),
        )
        assertEquals(
            listOf(CurrencyAmount("USD", -300L), CurrencyAmount("BRL", -1_500L), CurrencyAmount("EUR", -200L)),
            ledger(principal = "USD").dayTotals(day),
        )
        assertEquals(emptyList(), ledger().dayTotals(StatementDay(TODAY, emptyList())))
    }

    @Test
    fun `GIVEN a day with only a foreign entry WHEN totalling the day THEN the principal total is absent`() {
        val day = StatementDay(TODAY, listOf(transaction("c", amountCents = -300L, accountId = "usd")))

        assertEquals(listOf(CurrencyAmount("USD", -300L)), ledger().dayTotals(day))
    }

    @Test
    fun `GIVEN pending entries in several currencies WHEN resolving THEN all are listed and summed by currency`() {
        val subject = ledger(
            transaction("a", amountCents = -1_000L, accountId = "brl", date = LocalDate(2026, 6, 10)),
            transaction("b", amountCents = -300L, accountId = "usd", date = LocalDate(2026, 6, 11)),
            transaction("c", type = TransactionType.INCOME, amountCents = 500L, accountId = "usd", date = TODAY),
            transaction("d", amountCents = -700L, accountId = "eur", date = LocalDate(2026, 6, 12)),
        )

        assertEquals(listOf("a", "b", "d", "c"), subject.toResolve().map { it.id })
        assertEquals(
            listOf(CurrencyAmount("BRL", -1_000L), CurrencyAmount("EUR", -700L), CurrencyAmount("USD", 200L)),
            subject.toResolveTotals(),
        )
    }

    @Test
    fun `GIVEN spending in two currencies WHEN reporting THEN the ranking and the flow use the principal only`() {
        val entries = arrayOf(
            transaction("brl", amountCents = -1_000L, accountId = "brl", settled = true),
            transaction("usd", amountCents = -9_000L, accountId = "usd", settled = true),
            income("usdIn", 4_000L, settled = true),
        )
        val subject = ledger(*entries)

        val report = subject.spendingReport(InsightsFilter(), emptyList())

        assertEquals(1_000L, report.totalCents)
        assertEquals(0L, report.incomeCents)
        assertEquals(1, report.categories.size)
        assertEquals(1_000L, subject.monthlyFlow(InsightsFilter()).last().expenseCents)
        val inDollars = ledger(*entries, principal = "USD").spendingReport(InsightsFilter(), emptyList())
        assertEquals(9_000L, inDollars.totalCents)
        assertEquals(4_000L, inDollars.incomeCents)
    }

    @Test
    fun `GIVEN a series on a foreign account WHEN measuring the impact THEN the balance change is in its currency`() {
        val usdSeries = series("s", currency = "USD", accountId = "usd")
        val occurrence = transaction(
            "o1",
            accountId = "usd",
            amountCents = -1_000L,
            seriesId = "s",
            occurrenceMonth = YearMonth(2026, 6),
            settled = true,
        )

        val impact = seriesImpact(usdSeries, listOf(occurrence), "o1", listOf(reais, dollars), TODAY)

        assertEquals(1_000L, impact?.balanceChangeIfDeletedCents)
    }

    private val archivedDollars = account("usd", 0L, currency = "USD", archived = true)

    @Test
    fun `GIVEN an archived foreign account WHEN no listed entry is its own THEN no note is needed`() {
        val subject = ledger(accounts = listOf(reais, archivedDollars))

        assertFalse(subject.hasOtherCurrencies(listOf(transaction("b", accountId = "brl"))))
    }

    @Test
    fun `GIVEN an archived foreign account WHEN an entry comes from or goes to it THEN the note is needed`() {
        val subject = ledger(accounts = listOf(reais, archivedDollars))

        assertTrue(subject.hasOtherCurrencies(listOf(transaction("u", accountId = "usd"))))
        assertTrue(subject.hasOtherCurrencies(listOf(transfer(counterAmount = 700L))))
    }

    @Test
    fun `GIVEN an active foreign account without listed entries WHEN checking THEN no note is needed`() {
        assertFalse(ledger(accounts = listOf(reais, dollars)).hasOtherCurrencies(emptyList()))
    }

    @Test
    fun `GIVEN only entries that do not count WHEN totalling in the principal THEN there is no total`() {
        val entries = listOf(
            transfer(counterAmount = 700L),
            transaction("adjust", type = TransactionType.ADJUSTMENT, accountId = "brl"),
            transaction("left-out", accountId = "brl", excludedFromTotals = true),
            transaction("dollar", accountId = "usd"),
        )

        assertNull(ledger().principalTotalCents(entries))
    }

    @Test
    fun `GIVEN income and expense that cancel out WHEN totalling in the principal THEN the total is zero`() {
        val entries = listOf(
            transaction("out", amountCents = -500L, accountId = "brl"),
            transaction("in", type = TransactionType.INCOME, amountCents = 500L, accountId = "brl"),
        )

        assertEquals(0L, ledger().principalTotalCents(entries))
    }

    @Test
    fun `GIVEN an archived foreign account WHEN analysing THEN only entries of the range count`() {
        val june = DateRange(LocalDate(2026, 6, 1), TODAY)
        val may = transaction("may", accountId = "usd", date = LocalDate(2026, 5, 10), settled = true)
        val inJune = transaction("june", accountId = "usd", date = paidDay, settled = true)
        val accounts = listOf(reais, archivedDollars)

        assertFalse(ledger(may, accounts = accounts).hasOtherFlowCurrencies(june))
        assertTrue(ledger(may, inJune, accounts = accounts).hasOtherFlowCurrencies(june))
    }

    @Test
    fun `GIVEN a transfer or an account out of the flow WHEN analysing THEN they do not count`() {
        val june = DateRange(LocalDate(2026, 6, 1), TODAY)
        val out = account("out", currency = "USD", includeInTotal = false)
        val outEntry = transaction("o", accountId = "out", date = paidDay, settled = true)

        assertFalse(ledger(transfer(700L), accounts = listOf(reais, archivedDollars)).hasOtherFlowCurrencies(june))
        assertFalse(ledger(outEntry, accounts = listOf(reais, out)).hasOtherFlowCurrencies(june))
        assertFalse(ledger(accounts = listOf(reais, dollars)).hasOtherFlowCurrencies(june))
    }
}
