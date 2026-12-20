package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransferPreviewTest : BaseTest() {

    private val nubank = account(id = "nu", openingBalanceCents = 100_000L)
    private val inter = account(id = "in", openingBalanceCents = 20_000L)
    private val tomorrow = TODAY.plus(1, DateTimeUnit.DAY)

    private fun ledger(accounts: List<FinancialAccount>, vararg entries: FinancialTransaction) =
        Ledger(accounts = accounts, transactions = entries.toList(), today = TODAY)

    private fun preview(
        ledger: Ledger,
        from: String? = "nu",
        to: String? = "in",
        amount: Long = 30_000L,
        date: kotlinx.datetime.LocalDate? = TODAY,
        settled: Boolean = true,
        editing: String? = null,
        counterAmount: Long? = null,
    ) = ledger.previewTransfer(from, to, amount, date, settled, editing, counterAmount)

    private fun storedTransfer(id: String = "t", from: String = "nu", to: String = "in", settled: Boolean = true) =
        transaction(
            id = id,
            type = TransactionType.TRANSFER,
            amountCents = -30_000L,
            accountId = from,
            counterAccountId = to,
            settledOn = TODAY.takeIf { settled },
        )

    @Test
    fun `GIVEN a transfer paid today WHEN previewing THEN the origin drops and the destination rises`() {
        val result = preview(ledger(listOf(nubank, inter)))

        assertEquals(TransferSideBalance(100_000L, 70_000L), result.from)
        assertEquals(TransferSideBalance(20_000L, 50_000L), result.to)
        assertFalse(result.pending)
    }

    @Test
    fun `GIVEN a transfer paid on a past date WHEN previewing THEN the balances change`() {
        val result = preview(ledger(listOf(nubank, inter)), date = TODAY.plus(-3, DateTimeUnit.DAY))

        assertEquals(70_000L, result.from?.afterCents)
        assertFalse(result.pending)
    }

    @Test
    fun `GIVEN a pending transfer WHEN previewing THEN the balances stay and it is marked as pending`() {
        val result = preview(ledger(listOf(nubank, inter)), settled = false)

        assertEquals(TransferSideBalance(100_000L, 100_000L), result.from)
        assertEquals(TransferSideBalance(20_000L, 20_000L), result.to)
        assertTrue(result.pending)
    }

    @Test
    fun `GIVEN a future dated transfer WHEN previewing THEN the balances stay even if marked as paid`() {
        val result = preview(ledger(listOf(nubank, inter)), date = tomorrow, settled = true)

        assertEquals(100_000L, result.from?.afterCents)
        assertTrue(result.pending)
    }

    @Test
    fun `GIVEN no date yet WHEN previewing THEN the transfer is not applied`() {
        val result = preview(ledger(listOf(nubank, inter)), date = null)

        assertEquals(100_000L, result.from?.afterCents)
        assertTrue(result.pending)
    }

    @Test
    fun `GIVEN an empty amount WHEN previewing THEN the balances stay and nothing is pending`() {
        val result = preview(ledger(listOf(nubank, inter)), amount = 0L)

        assertEquals(TransferSideBalance(100_000L, 100_000L), result.from)
        assertFalse(result.pending)
    }

    @Test
    fun `GIVEN a pending amount of zero WHEN previewing THEN there is nothing to wait for`() {
        assertFalse(preview(ledger(listOf(nubank, inter)), amount = 0L, settled = false).pending)
    }

    @Test
    fun `GIVEN a stored paid transfer WHEN editing it with the same values THEN it does not count twice`() {
        val stored = storedTransfer()
        val result = preview(ledger(listOf(nubank, inter), stored), editing = "t")

        assertEquals(TransferSideBalance(70_000L, 70_000L), result.from)
        assertEquals(TransferSideBalance(50_000L, 50_000L), result.to)
    }

    @Test
    fun `GIVEN a stored paid transfer WHEN editing its amount THEN only the new amount is applied`() {
        val stored = storedTransfer()
        val result = preview(ledger(listOf(nubank, inter), stored), amount = 10_000L, editing = "t")

        assertEquals(TransferSideBalance(70_000L, 90_000L), result.from)
        assertEquals(TransferSideBalance(50_000L, 30_000L), result.to)
    }

    @Test
    fun `GIVEN a stored paid transfer WHEN swapping the accounts THEN the old effect leaves both`() {
        val stored = storedTransfer()
        val result = preview(ledger(listOf(nubank, inter), stored), from = "in", to = "nu", editing = "t")

        assertEquals(TransferSideBalance(50_000L, -10_000L), result.from)
        assertEquals(TransferSideBalance(70_000L, 130_000L), result.to)
    }

    @Test
    fun `GIVEN a stored paid transfer WHEN editing it to another destination THEN the old destination is restored`() {
        val third = account(id = "xp", openingBalanceCents = 5_000L)
        val stored = storedTransfer()
        val result = preview(ledger(listOf(nubank, inter, third), stored), to = "xp", editing = "t")

        assertEquals(TransferSideBalance(70_000L, 70_000L), result.from)
        assertEquals(TransferSideBalance(5_000L, 35_000L), result.to)
    }

    @Test
    fun `GIVEN a stored paid transfer WHEN editing it to pending THEN the balances go back as if it were not paid`() {
        val stored = storedTransfer()
        val result = preview(ledger(listOf(nubank, inter), stored), settled = false, editing = "t")

        assertEquals(TransferSideBalance(70_000L, 100_000L), result.from)
        assertTrue(result.pending)
    }

    @Test
    fun `GIVEN a stored pending transfer WHEN editing it THEN the current balances are untouched by it`() {
        val stored = storedTransfer(settled = false)
        val result = preview(ledger(listOf(nubank, inter), stored), editing = "t")

        assertEquals(TransferSideBalance(100_000L, 70_000L), result.from)
    }

    @Test
    fun `GIVEN the same account on both sides WHEN previewing THEN there is no preview`() {
        val result = preview(ledger(listOf(nubank, inter)), to = "nu")

        assertNull(result.from)
        assertNull(result.to)
    }

    @Test
    fun `GIVEN a side without an account WHEN previewing THEN only the other side has balances`() {
        val result = preview(ledger(listOf(nubank, inter)), to = null)

        assertEquals(TransferSideBalance(100_000L, 70_000L), result.from)
        assertNull(result.to)
    }

    @Test
    fun `GIVEN an unknown account id WHEN previewing THEN that side is empty`() {
        val result = preview(ledger(listOf(nubank, inter)), from = "gone")

        assertNull(result.from)
        assertEquals(50_000L, result.to?.afterCents)
    }

    @Test
    fun `GIVEN an archived account WHEN previewing THEN its balance is still shown`() {
        val archived = account(id = "in", openingBalanceCents = 20_000L, archived = true)
        val result = preview(ledger(listOf(nubank, archived)))

        assertEquals(TransferSideBalance(20_000L, 50_000L), result.to)
    }

    @Test
    fun `GIVEN an account out of the balance total WHEN previewing THEN its balance is still shown`() {
        val outside = account(id = "in", openingBalanceCents = 20_000L, includeInTotal = false)

        assertEquals(50_000L, preview(ledger(listOf(nubank, outside))).to?.afterCents)
    }

    @Test
    fun `GIVEN a negative balance WHEN previewing THEN it is kept with its sign`() {
        val overdrawn = account(id = "nu", openingBalanceCents = 10_000L)
        val result = preview(ledger(listOf(overdrawn, inter)))

        assertEquals(TransferSideBalance(10_000L, -20_000L), result.from)
    }

    @Test
    fun `GIVEN accounts in different currencies WHEN previewing THEN the destination gains the destination amount`() {
        val dollars = inter.copy(currency = "USD")
        val result = preview(ledger(listOf(nubank, dollars)), counterAmount = 5_500L)

        assertEquals(TransferSideBalance(100_000L, 70_000L), result.from)
        assertEquals(TransferSideBalance(20_000L, 25_500L), result.to)
    }

    @Test
    fun `GIVEN different currencies without the destination amount WHEN previewing THEN only the origin shows`() {
        val dollars = inter.copy(currency = "USD")
        val withoutAmount = preview(ledger(listOf(nubank, dollars)))
        val zeroAmount = preview(ledger(listOf(nubank, dollars)), counterAmount = 0L)

        assertEquals(TransferSideBalance(100_000L, 70_000L), withoutAmount.from)
        assertNull(withoutAmount.to)
        assertNull(zeroAmount.to)
    }

    @Test
    fun `GIVEN two accounts in the same foreign currency WHEN previewing THEN the same amount moves`() {
        val result = preview(
            ledger(listOf(nubank.copy(currency = "USD"), inter.copy(currency = "USD"))),
            counterAmount = 999L,
        )

        assertEquals(TransferSideBalance(100_000L, 70_000L), result.from)
        assertEquals(TransferSideBalance(20_000L, 50_000L), result.to)
    }

    @Test
    fun `GIVEN a stored transfer between currencies WHEN editing it THEN its own amount leaves the balance`() {
        val dollars = inter.copy(currency = "USD")
        val stored = storedTransfer().copy(counterAmountCents = 5_500L)
        val result = preview(ledger(listOf(nubank, dollars), stored), editing = "t", counterAmount = 6_000L)

        assertEquals(TransferSideBalance(25_500L, 26_000L), result.to)
        assertEquals(TransferSideBalance(70_000L, 70_000L), result.from)
    }

    @Test
    fun `GIVEN other settled movements WHEN previewing THEN the balances come from the ledger rule`() {
        val salary = transaction(
            "salary",
            type = TransactionType.INCOME,
            amountCents = 5_000L,
            settledOn = TODAY,
            accountId = "nu",
        )
        val result = preview(ledger(listOf(nubank, inter), salary))

        assertEquals(TransferSideBalance(105_000L, 75_000L), result.from)
    }
}
