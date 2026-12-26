package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatementTest : BaseTest() {

    private val june = YearMonth(2026, 6)
    private val categories = listOf(
        Category("c", "Alimentação", "AL", CategoryFlow.EXPENSE, null, NOW, NOW),
        Category("o", "Outros", "OU", CategoryFlow.EXPENSE, "other_expense", NOW, NOW),
    )

    private val ledger = Ledger(
        accounts = listOf(account("a"), account("b")),
        transactions = listOf(
            transaction("today", amountCents = -2_000L, date = TODAY, settled = true),
            transaction("income", TransactionType.INCOME, 5_000L, LocalDate(2026, 6, 10), true),
            transaction("old-overdue", amountCents = -900L, date = LocalDate(2026, 4, 3)),
            transaction("july", amountCents = -700L, date = LocalDate(2026, 7, 2)),
            transaction("deleted-category", amountCents = -300L, date = LocalDate(2026, 5, 20), categoryId = "gone"),
            transaction("transfer", TransactionType.TRANSFER, -150_000L, TODAY, true, counterAccountId = "b"),
        ),
        today = TODAY,
    )

    @Test
    fun `GIVEN a month WHEN listing all THEN only that month comes newest day first`() {
        val days = ledger.statementDays(june, StatementFilter.ALL)

        assertEquals(listOf(TODAY, LocalDate(2026, 6, 10)), days.map { it.date })
        assertEquals(setOf("today", "transfer"), days.first().transactions.map { it.id }.toSet())
    }

    @Test
    fun `GIVEN overdue ones from earlier months WHEN listing to resolve THEN they come and the month is ignored`() {
        val days = ledger.statementDays(YearMonth(2026, 1), StatementFilter.TO_RESOLVE)

        assertEquals(setOf("old-overdue", "deleted-category"), days.flatMap { it.transactions }.map { it.id }.toSet())
    }

    @Test
    fun `GIVEN pending ones of different dates WHEN listing to resolve THEN the oldest comes first`() {
        val days = ledger.statementDays(june, StatementFilter.TO_RESOLVE)

        assertEquals(listOf(LocalDate(2026, 4, 3), LocalDate(2026, 5, 20)), days.map { it.date })
    }

    @Test
    fun `GIVEN past and future results WHEN searching THEN today and the past come first and the future last`() {
        val future = listOf(LocalDate(2026, 8, 2), LocalDate(2026, 7, 2))
        val found = Ledger(
            accounts = listOf(account("a")),
            transactions = (future + listOf(TODAY, LocalDate(2026, 4, 3), LocalDate(2026, 6, 10)))
                .map { transaction(it.toString(), amountCents = -100L, date = it) },
            today = TODAY,
        )

        val days = found.statementDays(june, StatementFilter.ALL, TransactionSearch("1,00", found.accounts, categories))

        val expected = listOf(TODAY, LocalDate(2026, 6, 10), LocalDate(2026, 4, 3)) + future.reversed()
        assertEquals(expected, days.map { it.date })
    }

    @Test
    fun `GIVEN income and expense filters WHEN listing THEN only that type stays`() {
        assertEquals(listOf("income"), ledger.statementDays(june, StatementFilter.INCOME).flatMap { it.transactions }.map { it.id })
        assertEquals(listOf("today"), ledger.statementDays(june, StatementFilter.EXPENSE).flatMap { it.transactions }.map { it.id })
    }

    @Test
    fun `GIVEN a search WHEN listing THEN every month is searched ignoring accents and case`() {
        val search = TransactionSearch("ALIMENTACAO", ledger.accounts, categories)

        val ids = ledger.statementDays(june, StatementFilter.ALL, search).flatMap { it.transactions }.map { it.id }

        assertTrue("today" in ids && "old-overdue" in ids && "july" in ids)
        assertTrue("transfer" !in ids)
    }

    @Test
    fun `GIVEN a deleted category WHEN searching others THEN the entry is found by the shown category`() {
        val search = TransactionSearch("outros", ledger.accounts, categories)

        val ids = ledger.statementDays(june, StatementFilter.ALL, search).flatMap { it.transactions }.map { it.id }

        assertTrue("deleted-category" in ids)
    }

    @Test
    fun `GIVEN amounts WHEN searching by value THEN formatted and plain forms match`() {
        val grouped = TransactionSearch("1.500,00", ledger.accounts, categories)
        val plain = TransactionSearch("1500,00", ledger.accounts, categories)

        assertEquals(listOf("transfer"), ledger.statementDays(june, StatementFilter.ALL, grouped).flatMap { it.transactions }.map { it.id })
        assertEquals(listOf("transfer"), ledger.statementDays(june, StatementFilter.ALL, plain).flatMap { it.transactions }.map { it.id })
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN searching by value THEN the amount that arrived matches too`() {
        val crossLedger = Ledger(
            accounts = listOf(account("a"), account("b")),
            transactions = listOf(
                transaction(
                    "cross",
                    TransactionType.TRANSFER,
                    -50_000L,
                    TODAY,
                    true,
                    counterAccountId = "b",
                    counterAmountCents = 9_876L,
                ),
            ),
            today = TODAY,
        )
        val arrived = TransactionSearch("98,76", crossLedger.accounts, categories)
        val left = TransactionSearch("500,00", crossLedger.accounts, categories)
        val other = TransactionSearch("11,11", crossLedger.accounts, categories)

        assertEquals(listOf("cross"), crossLedger.statementDays(june, StatementFilter.ALL, arrived).flatMap { it.transactions }.map { it.id })
        assertEquals(listOf("cross"), crossLedger.statementDays(june, StatementFilter.ALL, left).flatMap { it.transactions }.map { it.id })
        assertTrue(crossLedger.statementDays(june, StatementFilter.ALL, other).isEmpty())
    }

    @Test
    fun `GIVEN an account name WHEN searching THEN entries of that account match including transfer destination`() {
        val search = TransactionSearch("account b", ledger.accounts, categories)

        val ids = ledger.statementDays(june, StatementFilter.ALL, search).flatMap { it.transactions }.map { it.id }

        assertEquals(listOf("transfer"), ids.filter { it == "transfer" })
    }

    @Test
    fun `GIVEN a blank text WHEN building a search THEN there is none`() {
        assertNull(TransactionSearch("   ", ledger.accounts, categories))
    }

    @Test
    fun `GIVEN a transfer without description and an adjustment WHEN searching their titles THEN they are found`() {
        val titles = GenericEntryTitles(transfer = "Transferência", adjustment = "Ajuste de saldo")
        val withAdjustment = Ledger(
            accounts = ledger.accounts,
            transactions = ledger.transactions + transaction("adj", TransactionType.ADJUSTMENT, 500L, TODAY, true),
            today = TODAY,
        )

        val transfers = TransactionSearch("transferencia", ledger.accounts, categories, titles)
        val adjustments = TransactionSearch("ajuste", ledger.accounts, categories, titles)

        assertEquals(listOf("transfer"), withAdjustment.transactions.filter { transfers!!.matches(it) }.map { it.id })
        assertEquals(listOf("adj"), withAdjustment.transactions.filter { adjustments!!.matches(it) }.map { it.id })
    }

    @Test
    fun `GIVEN an account left out of the totals WHEN summing a day THEN its entries do not count`() {
        val mixed = Ledger(
            accounts = listOf(account("a"), account("out", includeInTotal = false)),
            transactions = listOf(
                transaction("in", amountCents = -2_000L, date = TODAY, settled = true),
                transaction("pending", amountCents = -500L, date = TODAY, accountId = "a"),
                transaction("out", amountCents = -9_000L, date = TODAY, accountId = "out"),
            ),
            today = TODAY,
        )
        val day = mixed.statementDays(june, StatementFilter.ALL).single()

        assertEquals(-2_500L, mixed.dayTotals(day).single().cents)
        assertEquals(emptyList(), mixed.dayTotals(StatementDay(TODAY, mixed.transactions.filter { it.id == "out" })))
    }

    @Test
    fun `GIVEN the symbol of any supported currency WHEN searching by value THEN it is ignored`() {
        val typed = listOf("R$ 1.500,00", "-US$ 1500,00", "ar$1500", "€ 1.500,00", "£1500,00", "C$ 1500", "CHF 1500,00")
        (typed + "a$ 1.500").forEach { text ->
            val search = TransactionSearch(text, ledger.accounts, categories)

            assertEquals(
                listOf("transfer"),
                ledger.statementDays(june, StatementFilter.ALL, search).flatMap { it.transactions }.map { it.id },
                text,
            )
        }
    }
}
