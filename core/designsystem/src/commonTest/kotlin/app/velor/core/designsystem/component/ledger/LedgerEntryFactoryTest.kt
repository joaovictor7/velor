package app.velor.core.designsystem.component.ledger

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class LedgerEntryFactoryTest {

    private val now = Instant.fromEpochSeconds(1_700_000_000)
    private val today = LocalDate(2026, 12, 18)

    private fun account(id: String, archived: Boolean = false, currency: String = "BRL") = FinancialAccount(
        id = id,
        name = "Account $id",
        sigla = id.uppercase(),
        kind = AccountKind.CHECKING,
        openingBalanceCents = 0L,
        openingDate = LocalDate(2026, 1, 1),
        currency = currency,
        archivedAt = if (archived) now else null,
        createdAt = now,
        updatedAt = now,
    )

    private fun transfer(from: String, to: String) = FinancialTransaction(
        id = "t",
        type = TransactionType.TRANSFER,
        amountCents = -1_000L,
        date = today,
        settledOn = today,
        accountId = from,
        counterAccountId = to,
        createdAt = now,
        updatedAt = now,
    )

    private fun currencyFactory() = LedgerEntryFactory(
        Ledger(listOf(account("a"), account("b", currency = "USD"), account("c")), emptyList(), today),
        emptyList(),
        emptyList(),
    )

    private fun entry(accounts: List<FinancialAccount>, logos: Map<String, String?>): LedgerEntry {
        val ledger = Ledger(accounts, emptyList(), today)
        val factory = LedgerEntryFactory(ledger, emptyList(), emptyList(), logoOf = { logos[it.id] })
        return factory.create(transfer("a", "b"))
    }

    @Test
    fun `GIVEN different logos WHEN creating THEN none is shared`() {
        val entry = entry(listOf(account("a"), account("b")), mapOf("a" to "x.svg", "b" to "y.svg"))

        assertFalse(entry.accountLogoShared)
        assertFalse(entry.counterAccountLogoShared)
    }

    @Test
    fun `GIVEN the same logo on two active accounts WHEN creating THEN both are shared`() {
        val entry = entry(listOf(account("a"), account("b")), mapOf("a" to "x.svg", "b" to "x.svg"))

        assertTrue(entry.accountLogoShared)
        assertTrue(entry.counterAccountLogoShared)
    }

    @Test
    fun `GIVEN the same logo on an archived account WHEN creating THEN only the archived one is shared`() {
        val entry = entry(listOf(account("a"), account("b", archived = true)), mapOf("a" to "x.svg", "b" to "x.svg"))

        assertFalse(entry.accountLogoShared)
        assertTrue(entry.counterAccountLogoShared)
    }

    @Test
    fun `GIVEN no logo on the accounts WHEN creating THEN none is shared`() {
        val entry = entry(listOf(account("a"), account("b")), mapOf("a" to null, "b" to null))

        assertFalse(entry.accountLogoShared)
        assertFalse(entry.counterAccountLogoShared)
    }

    @Test
    fun `GIVEN a logo repeated by a third account WHEN creating a transfer THEN only that side is shared`() {
        val accounts = listOf(account("a"), account("b"), account("c"))
        val entry = entry(accounts, mapOf("a" to "x.svg", "b" to "y.svg", "c" to "x.svg"))

        assertTrue(entry.accountLogoShared)
        assertFalse(entry.counterAccountLogoShared)
        assertEquals("x.svg", entry.accountLogoUrl)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN seen from the origin THEN it shows what left in its currency`() {
        val entry = currencyFactory().create(transfer("a", "b").copy(counterAmountCents = 200L), "a")

        assertEquals("BRL", entry.currencyCode)
        assertEquals(-1_000L, entry.amountCents)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN seen from the destination THEN it shows what arrived there`() {
        val entry = currencyFactory().create(transfer("a", "b").copy(counterAmountCents = 200L), "b")

        assertEquals("USD", entry.currencyCode)
        assertEquals(200L, entry.amountCents)
        assertTrue(entry.signed)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN seen without an account THEN it is unsigned as it left`() {
        val entry = currencyFactory().create(transfer("a", "b").copy(counterAmountCents = 200L))

        assertEquals("BRL", entry.currencyCode)
        assertEquals(1_000L, entry.amountCents)
        assertFalse(entry.signed)
    }

    @Test
    fun `GIVEN a transfer in one currency WHEN seen from the destination THEN it shows the same amount arriving`() {
        val entry = currencyFactory().create(transfer("a", "c"), "c")

        assertEquals("BRL", entry.currencyCode)
        assertEquals(1_000L, entry.amountCents)
    }

    @Test
    fun `GIVEN an expense in another currency WHEN creating THEN it uses the currency of its account`() {
        val expense = transfer("b", "a").copy(type = TransactionType.EXPENSE, counterAccountId = null)
        val entry = currencyFactory().create(expense)

        assertEquals("USD", entry.currencyCode)
        assertEquals(-1_000L, entry.amountCents)
    }

    @Test
    fun `GIVEN a transaction not yet sent WHEN creating THEN the entry is unsent only for it`() {
        val sent = transfer("a", "c").copy(id = "sent")
        val unsent = sent.copy(id = "unsent")
        val ledger = Ledger(
            listOf(account("a"), account("c")), listOf(sent, unsent), today, unsentTransactionIds = setOf("unsent"),
        )
        val factory = LedgerEntryFactory(ledger, emptyList(), emptyList())

        assertTrue(factory.create(unsent).unsent)
        assertFalse(factory.create(sent).unsent)
    }
}
