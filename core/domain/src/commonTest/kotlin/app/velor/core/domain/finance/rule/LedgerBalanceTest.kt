package app.velor.core.domain.finance.rule

import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LedgerBalanceTest : BaseTest() {

    private val settledDay = LocalDate(2026, 6, 2)

    @Test
    fun `GIVEN settled and pending expenses WHEN computing balance and forecast THEN only settled moves the balance`() {
        val ledger = Ledger(
            accounts = listOf(account(openingBalanceCents = 100_000L)),
            transactions = listOf(
                transaction("paid", amountCents = -20_000L, settledOn = settledDay),
                transaction("pending", amountCents = -5_000L),
            ),
            today = TODAY,
        )

        assertEquals(80_000L, ledger.balance("a"))
        assertEquals(75_000L, ledger.forecastBalance("a"))
    }

    @Test
    fun `GIVEN a settled transfer WHEN computing balances THEN origin loses and destination gains the same amount`() {
        val ledger = Ledger(
            accounts = listOf(account("a", 100_000L), account("b", 10_000L)),
            transactions = listOf(
                transaction(
                    "transfer",
                    type = TransactionType.TRANSFER,
                    amountCents = -30_000L,
                    settledOn = settledDay,
                    counterAccountId = "b",
                ),
            ),
            today = TODAY,
        )

        assertEquals(70_000L, ledger.balance("a"))
        assertEquals(40_000L, ledger.balance("b"))
        assertEquals(110_000L, ledger.totalBalance())
    }

    @Test
    fun `GIVEN a settled transfer WHEN summarizing the month THEN it counts neither as income nor as expense`() {
        val ledger = Ledger(
            accounts = listOf(account("a", 100_000L), account("b")),
            transactions = listOf(
                transaction(
                    "transfer",
                    type = TransactionType.TRANSFER,
                    amountCents = -30_000L,
                    settledOn = settledDay,
                    counterAccountId = "b",
                ),
            ),
            today = TODAY,
        )

        assertEquals(MonthSummary(0L, 0L, 0L, 0L), ledger.monthSummary())
    }

    @Test
    fun `GIVEN a pending transfer WHEN computing balances THEN balances do not move until it is settled`() {
        val ledger = Ledger(
            accounts = listOf(account("a", 100_000L), account("b")),
            transactions = listOf(
                transaction("transfer", type = TransactionType.TRANSFER, amountCents = -30_000L, counterAccountId = "b"),
            ),
            today = TODAY,
        )

        assertEquals(100_000L, ledger.balance("a"))
        assertEquals(0L, ledger.balance("b"))
        assertEquals(70_000L, ledger.forecastBalance("a"))
        assertEquals(30_000L, ledger.forecastBalance("b"))
    }

    @Test
    fun `GIVEN a settled adjustment WHEN computing balance THEN it moves the balance but not the month flow`() {
        val ledger = Ledger(
            accounts = listOf(account(openingBalanceCents = 10_000L)),
            transactions = listOf(
                transaction(
                    "adjustment",
                    type = TransactionType.ADJUSTMENT,
                    amountCents = -2_500L,
                    settledOn = settledDay,
                ),
            ),
            today = TODAY,
        )

        assertEquals(7_500L, ledger.balance("a"))
        assertEquals(MonthSummary(0L, 0L, 0L, 0L), ledger.monthSummary())
    }

    @Test
    fun `GIVEN an archived account WHEN computing total balance THEN it leaves the total but keeps its month flow`() {
        val ledger = Ledger(
            accounts = listOf(account("a", 50_000L), account("old", 20_000L, archived = true)),
            transactions = listOf(
                transaction("spent", amountCents = -4_000L, accountId = "old", settledOn = settledDay),
            ),
            today = TODAY,
        )

        assertEquals(50_000L, ledger.totalBalance())
        assertEquals(50_000L, ledger.totalForecast())
        assertEquals(16_000L, ledger.balance("old"))
        assertEquals(4_000L, ledger.monthSummary().expenseCents)
    }

    @Test
    fun `GIVEN an account outside the total WHEN summarizing THEN it leaves both the balance and the month flow`() {
        val ledger = Ledger(
            accounts = listOf(account("a", 50_000L), account("side", 20_000L, includeInTotal = false)),
            transactions = listOf(
                transaction("spent", amountCents = -4_000L, accountId = "side", settledOn = settledDay),
                transaction(
                    "earned",
                    type = TransactionType.INCOME,
                    amountCents = 9_000L,
                    accountId = "side",
                    settledOn = settledDay,
                ),
            ),
            today = TODAY,
        )

        assertEquals(50_000L, ledger.totalBalance())
        assertEquals(MonthSummary(0L, 0L, 0L, 0L), ledger.monthSummary())
        assertEquals(25_000L, ledger.balance("side"))
    }

    @Test
    fun `GIVEN an overdue pending expense WHEN forecasting the current month THEN it is included`() {
        val ledger = Ledger(
            accounts = listOf(account(openingBalanceCents = 10_000L)),
            transactions = listOf(
                transaction("overdue", amountCents = -3_000L, date = LocalDate(2026, 4, 5)),
                transaction("next-month", amountCents = -9_000L, date = LocalDate(2026, 7, 5)),
            ),
            today = TODAY,
        )

        assertEquals(7_000L, ledger.forecastBalance("a"))
    }

    @Test
    fun `GIVEN a balance different from the real one WHEN adjusting THEN builds a settled adjustment with the difference`() {
        val ledger = Ledger(listOf(account(openingBalanceCents = 10_000L)), emptyList(), TODAY)

        val adjustment = adjustBalance(ledger, account(openingBalanceCents = 10_000L), 12_500L, FakeIdGenerator(), NOW)
            .getOrNull()

        assertNotNull(adjustment)
        assertEquals(TransactionType.ADJUSTMENT, adjustment.type)
        assertEquals(2_500L, adjustment.amountCents)
        assertEquals(TODAY, adjustment.settledOn)
        assertEquals(TODAY, adjustment.date)
        assertNull(adjustment.categoryId)
    }

    @Test
    fun `GIVEN a real balance below the current one WHEN adjusting THEN the adjustment is negative and fixes the balance`() {
        val acc = account(openingBalanceCents = 10_000L)
        val ledger = Ledger(listOf(acc), emptyList(), TODAY)

        val adjustment = adjustBalance(ledger, acc, 4_000L, FakeIdGenerator(), NOW).getOrNull()

        assertNotNull(adjustment)
        assertEquals(-6_000L, adjustment.amountCents)
        assertEquals(4_000L, Ledger(listOf(acc), listOf(adjustment), TODAY).balance("a"))
    }

    @Test
    fun `GIVEN the real balance equal to the current one WHEN adjusting THEN fails with no difference`() {
        val acc = account(openingBalanceCents = 10_000L)

        val result = adjustBalance(Ledger(listOf(acc), emptyList(), TODAY), acc, 10_000L, FakeIdGenerator(), NOW)

        assertEquals(FinanceError.NoBalanceDifference, result.errorOrNull())
    }

    @Test
    fun `GIVEN an entry paid with a future payment date WHEN asking the balance THEN it is already out`() {
        val date = TODAY.plus(1, DateTimeUnit.MONTH)
        val ledger = Ledger(listOf(account("a")), listOf(transaction("t", date = date, settledOn = date)), TODAY)

        assertEquals(-1_000L, ledger.balance("a"))
    }
}
