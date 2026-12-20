package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatementGroupTest {

    private val card = account("a", settleInstallmentsFrom = LocalDate(2025, 1, 1), statementClosingDay = 20)
    private val usd = account("usd", currency = "USD", settleInstallmentsFrom = LocalDate(2025, 1, 1))
    private val hidden = account(
        "hidden", includeInTotal = false, settleInstallmentsFrom = LocalDate(2025, 1, 1), statementClosingDay = 20,
    )
    private val today = LocalDate(2026, 3, 10)
    private val january = YearMonth(2026, 1)
    private val february = YearMonth(2026, 2)

    private fun marked(
        id: String,
        date: LocalDate,
        amount: Long = -10_000L,
        settledOn: LocalDate? = null,
        accountId: String = "a",
    ) = transaction(
        id, amountCents = amount, date = date, settledOn = settledOn, accountId = accountId,
        seriesId = "s", installmentNumber = 1, onNextStatement = true,
    )

    private val entries = listOf(
        marked("p1", LocalDate(2025, 12, 20)),
        marked("p2", LocalDate(2025, 12, 28), amount = -5_000L, settledOn = LocalDate(2026, 1, 5)),
        marked("p3", LocalDate(2026, 1, 20), amount = -7_000L),
        transaction("e1", amountCents = -2_000L, date = LocalDate(2026, 1, 10), settledOn = LocalDate(2026, 1, 10)),
        transaction(
            "e2", type = TransactionType.INCOME, amountCents = 30_000L, date = LocalDate(2026, 1, 12),
            settledOn = LocalDate(2026, 1, 12),
        ),
        transaction("e3", amountCents = -1_500L, date = LocalDate(2026, 2, 3)),
    )

    private fun ledger(vararg extra: FinancialTransaction) =
        Ledger(listOf(card, usd, hidden), entries + extra, today)

    @Test
    fun `GIVEN marked installments WHEN grouping a month THEN only those counting in it come newest first`() {
        val ledger = ledger()

        val ids = { month: YearMonth -> ledger.statementGroup(month, StatementFilter.ALL)?.transactions?.map { it.id } }
        assertEquals(listOf("p2", "p1"), ids(january))
        assertEquals(listOf("p3"), ids(february))
        assertNull(ledger.statementGroup(YearMonth(2026, 3), StatementFilter.ALL))
        assertNull(ledger.statementGroup(YearMonth(2025, 12), StatementFilter.ALL))
    }

    @Test
    fun `GIVEN a group WHEN reading its purchase month THEN it is the month before`() {
        assertEquals(YearMonth(2025, 12), ledger().statementGroup(january, StatementFilter.ALL)?.purchaseMonth)
        assertEquals(YearMonth(2025, 12), StatementGroup(YearMonth(2026, 1), emptyList()).purchaseMonth)
    }

    @Test
    fun `GIVEN filters WHEN grouping THEN expense keeps it and income or non month lists drop it`() {
        val ledger = ledger()

        assertEquals(2, ledger.statementGroup(january, StatementFilter.EXPENSE)?.transactions?.size)
        assertNull(ledger.statementGroup(january, StatementFilter.INCOME))
        assertNull(ledger.statementGroup(january, StatementFilter.TO_RESOLVE))
        val search = TransactionSearch("transaction", ledger.accounts, emptyList())
        assertNull(ledger.statementGroup(january, StatementFilter.ALL, search))
    }

    @Test
    fun `GIVEN several currencies and an account out of the totals WHEN totalling THEN only counted ones sum`() {
        val ledger = ledger(
            marked("u1", LocalDate(2025, 12, 5), amount = -300L, accountId = "usd"),
            marked("h1", LocalDate(2025, 12, 6), amount = -900L, accountId = "hidden"),
        )
        val group = ledger.statementGroup(january, StatementFilter.ALL)!!

        assertEquals(4, group.transactions.size)
        assertEquals(
            listOf(CurrencyAmount("BRL", -15_000L), CurrencyAmount("USD", -300L)),
            ledger.groupTotals(group),
        )
    }

    @Test
    fun `GIVEN a group with nothing counting WHEN totalling THEN there is no total`() {
        val ledger = Ledger(listOf(hidden), listOf(marked("h1", LocalDate(2025, 12, 6), accountId = "hidden")), today)

        assertTrue(ledger.groupTotals(ledger.statementGroup(january, StatementFilter.ALL)!!).isEmpty())
    }

    @Test
    fun `GIVEN marked installments in both neighbour months WHEN summing group and days THEN they equal the month`() {
        val ledger = ledger()

        listOf(january, february).forEach { month ->
            val group = ledger.statementGroup(month, StatementFilter.ALL)
            val groupTotal = group?.let { ledger.groupTotals(it).sumOf { total -> total.cents } } ?: 0L
            val daysTotal = ledger.statementDays(month, StatementFilter.ALL).sumOf { day -> ledger.dayTotals(day).sumOf { total -> total.cents } }

            assertEquals(ledger.monthSummary(month).forecastResultCents, groupTotal + daysTotal)
        }
        assertEquals(-15_000L, ledger.groupTotals(ledger.statementGroup(january, StatementFilter.ALL)!!).single().cents)
    }

    @Test
    fun `GIVEN a marked installment WHEN asking if a month lists it THEN the date month and the counting month do`() {
        val parcel = marked("p1", LocalDate(2025, 12, 20))
        val plain = transaction("e1", date = LocalDate(2025, 12, 20))

        assertTrue(parcel.listedInMonth(YearMonth(2025, 12)))
        assertTrue(parcel.listedInMonth(january))
        assertFalse(parcel.listedInMonth(february))
        assertTrue(plain.listedInMonth(plain.date.yearMonth))
        assertFalse(plain.listedInMonth(january))
    }

    @Test
    fun `GIVEN several accounts WHEN grouping one account THEN only its installments are in the group`() {
        val ledger = ledger(marked("h1", LocalDate(2025, 12, 22), accountId = "hidden"))

        val all = ledger.statementGroup(january, StatementFilter.ALL)?.transactions?.map { it.id }
        val hiddenOnly = ledger.statementGroup(january, StatementFilter.ALL, accountId = "hidden")?.transactions
        val cardOnly = ledger.statementGroup(january, StatementFilter.ALL, accountId = "a")?.transactions?.map { it.id }

        assertEquals(listOf("p2", "h1", "p1"), all)
        assertEquals(listOf("h1"), hiddenOnly?.map { it.id })
        assertEquals(listOf("p2", "p1"), cardOnly)
        assertNull(ledger.statementGroup(january, StatementFilter.ALL, accountId = "usd"))
    }

    @Test
    fun `GIVEN an account out of the totals WHEN totalling its group THEN it follows the account month summary`() {
        val ledger = ledger(marked("h1", LocalDate(2025, 12, 22), amount = -4_000L, accountId = "hidden"))
        val group = ledger.statementGroup(january, StatementFilter.ALL, accountId = "hidden")!!

        assertTrue(ledger.groupTotals(group).isEmpty())
        assertEquals(-4_000L, ledger.accountGroupTotal(group))
        assertEquals(-4_000L, ledger.accountMonthSummary("hidden", january).forecastResultCents)
    }
}
