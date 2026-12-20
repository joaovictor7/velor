package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExchangeCurrencyTest {

    private val newer = "2026-12-18T10:00:00.000Z"

    private fun account(id: String, currency: String) = FinancialAccount(
        id = id, name = "Conta $id", sigla = id.take(2).uppercase(), kind = AccountKind.CHECKING, currency = currency,
        openingBalanceCents = 0, openingDate = LocalDate(2026, 1, 1), createdAt = STAMP, updatedAt = STAMP,
    )

    private fun transfer(id: String, from: String, to: String, currency: String, counter: Long?) =
        FinancialTransaction(
            id = id, type = TransactionType.TRANSFER, amountCents = -1_000, date = LocalDate(2026, 7, 1),
            settledOn = LocalDate(2026, 7, 1), accountId = from, counterAccountId = to, counterAmountCents = counter,
            currency = currency, createdAt = STAMP, updatedAt = STAMP,
        )

    private fun expense(id: String, from: String, currency: String) = FinancialTransaction(
        id = id, type = TransactionType.EXPENSE, amountCents = -500, date = LocalDate(2026, 7, 2),
        settledOn = LocalDate(2026, 7, 2), accountId = from, categoryId = "category-food", currency = currency,
        createdAt = STAMP, updatedAt = STAMP,
    )

    private suspend fun twoCurrencyDevice(): MemoryStore {
        val store = MemoryStore()
        store.seedDefaults()
        listOf(account("brl-a", "BRL"), account("brl-b", "BRL"), account("usd-a", "USD"), account("empty", "BRL"))
            .forEach { store.accounts[it.id] = StoredRecord(it) }
        listOf(
            transfer("cross", "brl-a", "usd-a", "BRL", 700),
            transfer("same", "brl-a", "brl-b", "BRL", null),
            expense("dollars", "usd-a", "USD"),
        ).forEach { store.transactions[it.id] = StoredRecord(it) }
        val series = TransactionSeries(
            id = "ser-usd", kind = SeriesKind.MONTHLY, description = "Assinatura", accountId = "usd-a",
            categoryId = "category-food", excludedFromTotals = false, amountCents = -900, currency = "USD",
            installments = null, startDate = LocalDate(2026, 6, 5), endDate = LocalDate(2026, 6, 30), dayOfMonth = 5,
            createdAt = STAMP, updatedAt = STAMP,
        )
        store.series[series.id] = StoredRecord(series)
        return store
    }

    private suspend fun freshDevice() = MemoryStore().also { it.seedDefaults() }

    private fun List<List<String>>.rowOf(id: String) = indexOfFirst { it[1] == id }

    private fun withoutCounterColumn(zip: ByteArray) =
        editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val index = rows.first().indexOf("counter_amount_cents")
            rows.map { row -> row.filterIndexed { position, _ -> position != index } }
        }

    private fun ImportPreview.reasons() = issues.map { it.reason }

    private suspend fun MemoryStore.importZip(zip: ByteArray) = apply().invoke(prepare().invoke(zip))

    private fun editTransaction(zip: ByteArray, id: String, column: String, value: String) =
        editFile(zip, ExchangeFile.TRANSACTIONS) { it.setCell(it.rowOf(id), column, value) }

    @Test
    fun theCounterAmountColumnIsWrittenAtTheEndAndRoundTripsBetweenTwoCurrencies() = runTest {
        val source = twoCurrencyDevice()
        val zip = source.exportData().bytes

        val rows = readFiles(zip).getValue(ExchangeFile.TRANSACTIONS)
        assertEquals("counter_amount_cents", rows.first().dropLast(1).last())
        assertEquals("700", rows.cell(rows.rowOf("cross"), "counter_amount_cents"))
        assertEquals("", rows.cell(rows.rowOf("same"), "counter_amount_cents"))

        val target = freshDevice()
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        target.importZip(zip)

        assertEquals(700L, target.transactions.getValue("cross").value.counterAmountCents)
        assertEquals(null, target.transactions.getValue("same").value.counterAmountCents)
        assertEquals("USD", target.accounts.getValue("usd-a").value.currency)
        assertEquals("USD", target.series.getValue("ser-usd").value.currency)
    }

    @Test
    fun importingTheSameFileAgainChangesNothing() = runTest {
        val source = twoCurrencyDevice()
        val zip = source.exportData().bytes

        val preview = source.prepare().invoke(zip)

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed)
        assertEquals(3, preview.summary.transactions.unchanged)
    }

    @Test
    fun anOldFileWithoutTheColumnOpensWhenItHasNoTransferBetweenCurrencies() = runTest {
        val source = twoCurrencyDevice().also { it.delete("cross") }
        val old = withoutCounterColumn(source.exportData().bytes)

        val preview = freshDevice().prepare().invoke(old)

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertTrue(preview.summary.transactions.created > 0)
    }

    @Test
    fun anOldFileNeverErasesTheStoredCounterAmount() = runTest {
        val device = twoCurrencyDevice()
        val old = withoutCounterColumn(device.exportData().bytes)

        val preview = device.prepare().invoke(old)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed)
        assertEquals(0, preview.summary.transactions.updated)
        device.importZip(old)

        assertEquals(700L, device.transactions.getValue("cross").value.counterAmountCents)
    }

    @Test
    fun anEmptyCounterAmountOnATransferBetweenCurrenciesMeansNoInformation() = runTest {
        val device = twoCurrencyDevice()
        val blank = editTransaction(device.exportData().bytes, "cross", "counter_amount_cents", "")

        val preview = device.prepare().invoke(blank)

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed)
    }

    @Test
    fun aNewerOldFileUpdatesTheTransferAndKeepsTheStoredCounterAmount() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes
        val edited = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val row = rows.rowOf("cross")
            rows.setCell(row, "description", "Câmbio").setCell(row, "updated_at", newer).setCell(
                row, "counter_amount_cents", "",
            )
        }

        device.importZip(edited)

        val stored = device.transactions.getValue("cross").value
        assertEquals("Câmbio", stored.description)
        assertEquals(700L, stored.counterAmountCents)
    }

    @Test
    fun aNewTransferBetweenCurrenciesWithoutTheAmountIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes
        val old = withoutCounterColumn(zip)
        val emptyCell = editTransaction(zip, "cross", "counter_amount_cents", "")

        assertEquals(
            listOf(ImportIssueReason.MissingCounterAmount), freshDevice().prepare().invoke(old).reasons(),
        )
        assertEquals(
            listOf(ImportIssueReason.MissingCounterAmount), freshDevice().prepare().invoke(emptyCell).reasons(),
        )
    }

    @Test
    fun aTransferMovedToAnotherCurrencyDoesNotInheritTheStoredAmount() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes
        val moved = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val row = rows.rowOf("cross")
            rows.setCell(row, "counter_account_id", "empty").setCell(row, "counter_amount_cents", "")
                .setCell(row, "updated_at", newer)
        }

        val preview = device.prepare().invoke(moved)

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        val toDollars = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val row = rows.rowOf("same")
            rows.setCell(row, "counter_account_id", "usd-a").setCell(row, "updated_at", newer)
        }
        assertEquals(
            listOf(ImportIssueReason.MissingCounterAmount), device.prepare().invoke(toDollars).reasons(),
        )
    }

    @Test
    fun anAmountOnATransferBetweenAccountsOfTheSameCurrencyIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes
        val bad = editTransaction(zip, "same", "counter_amount_cents", "500")

        assertEquals(
            listOf(ImportIssueReason.UnexpectedCounterAmount), freshDevice().prepare().invoke(bad).reasons(),
        )
    }

    @Test
    fun anAmountOnAnEntryThatIsNotATransferIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes
        val bad = editTransaction(zip, "dollars", "counter_amount_cents", "500")

        assertEquals(
            listOf(ImportIssueReason.UnexpectedCounterAmount), freshDevice().prepare().invoke(bad).reasons(),
        )
    }

    @Test
    fun aZeroOrNegativeOrHugeAmountIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes

        assertEquals(
            listOf(ImportIssueReason.InvalidCounterAmount),
            freshDevice().prepare().invoke(editTransaction(zip, "cross", "counter_amount_cents", "0")).reasons(),
        )
        assertEquals(
            listOf(ImportIssueReason.InvalidCounterAmount),
            freshDevice().prepare().invoke(editTransaction(zip, "cross", "counter_amount_cents", "-700")).reasons(),
        )
        assertEquals(
            listOf(ImportIssueReason.AmountOutOfRange),
            freshDevice().prepare().invoke(
                editTransaction(zip, "cross", "counter_amount_cents", "100000000000"),
            ).reasons(),
        )
        assertEquals(
            listOf(ImportIssueReason.InvalidNumber),
            freshDevice().prepare().invoke(editTransaction(zip, "cross", "counter_amount_cents", "7,5")).reasons(),
        )
    }

    @Test
    fun theFinalStateDecidesWhetherTheAmountIsRequired() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes
        val accountToDollar = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("empty"), "currency", "USD").setCell(rows.rowOf("empty"), "updated_at", newer)
        }
        val transferToIt = editFile(accountToDollar, ExchangeFile.TRANSACTIONS) { rows ->
            val row = rows.rowOf("same")
            rows.setCell(row, "counter_account_id", "empty").setCell(row, "updated_at", newer)
        }

        val preview = device.prepare().invoke(transferToIt)

        assertEquals(listOf(ImportIssueReason.MissingCounterAmount), preview.reasons())
    }

    @Test
    fun aTransactionOrSeriesInAnotherCurrencyThanItsAccountIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes
        val transaction = editTransaction(zip, "dollars", "currency", "BRL")
        val series = editFile(zip, ExchangeFile.SERIES) { it.setCell(1, "currency", "BRL") }

        assertEquals(
            listOf(ImportIssueReason.CurrencyMismatch), freshDevice().prepare().invoke(transaction).reasons(),
        )
        assertEquals(listOf(ImportIssueReason.CurrencyMismatch), freshDevice().prepare().invoke(series).reasons())
    }

    @Test
    fun theFileCannotChangeTheCurrencyOfAnAccountWithEntriesOrSeries() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes

        listOf("brl-a", "usd-a").forEach { id ->
            val changed = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
                rows.setCell(rows.rowOf(id), "currency", "EUR").setCell(rows.rowOf(id), "updated_at", newer)
            }
            assertEquals(
                listOf(ImportIssueReason.CurrencyLocked), device.prepare().invoke(changed).reasons(), id,
            )
        }
    }

    @Test
    fun aDeletedEntryStillLocksTheCurrencyOfItsAccount() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes
        device.delete("same")
        val changed = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("brl-b"), "currency", "EUR").setCell(rows.rowOf("brl-b"), "updated_at", newer)
        }

        assertTrue(ImportIssueReason.CurrencyLocked in device.prepare().invoke(changed).reasons())
    }

    @Test
    fun anAccountWithoutEntriesCanChangeCurrencyButNotToAnUnsupportedOne() = runTest {
        val device = twoCurrencyDevice()
        val zip = device.exportData().bytes
        val toEuro = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("empty"), "currency", "EUR").setCell(rows.rowOf("empty"), "updated_at", newer)
        }
        val toYen = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("empty"), "currency", "JPY").setCell(rows.rowOf("empty"), "updated_at", newer)
        }

        assertEquals(0, device.prepare().invoke(toEuro).issueTotal)
        device.importZip(toEuro)
        assertEquals("EUR", device.accounts.getValue("empty").value.currency)
        assertEquals(
            listOf(ImportIssueReason.UnsupportedCurrency), twoCurrencyDevice().prepare().invoke(toYen).reasons(),
        )
    }

    @Test
    fun aNewAccountInAnUnsupportedCurrencyIsRefused() = runTest {
        val zip = twoCurrencyDevice().exportData().bytes
        val yen = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("usd-a"), "currency", "JPY")
        }
        val preview = freshDevice().prepare().invoke(yen)

        assertTrue(ImportIssueReason.UnsupportedCurrency in preview.reasons())
    }

    @Test
    fun anAccountKeepingAnUnsupportedCurrencyIsNotRefusedWhenItsNameChanges() = runTest {
        val device = twoCurrencyDevice()
        val yen = device.accounts.getValue("usd-a").value.copy(currency = "JPY")
        device.accounts["usd-a"] = StoredRecord(yen)
        device.transactions["dollars"] = StoredRecord(expense("dollars", "usd-a", "JPY"))
        device.series["ser-usd"] = StoredRecord(device.series.getValue("ser-usd").value.copy(currency = "JPY"))
        device.transactions["cross"] = StoredRecord(transfer("cross", "brl-a", "usd-a", "BRL", 700))
        val zip = device.exportData().bytes
        val renamed = editFile(zip, ExchangeFile.ACCOUNTS) { rows ->
            rows.setCell(rows.rowOf("usd-a"), "name", "Outro nome").setCell(rows.rowOf("usd-a"), "updated_at", newer)
        }

        val preview = device.prepare().invoke(renamed)

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.accounts.updated)
    }
}
