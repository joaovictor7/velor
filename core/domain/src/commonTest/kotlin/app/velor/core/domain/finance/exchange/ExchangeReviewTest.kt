package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ExchangeReviewTest {

    private suspend fun usedDevice() = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
    }

    private suspend fun newDevice() = MemoryStore().also { it.seedDefaults() }

    private suspend fun exportOf(store: MemoryStore) = store.exportData().bytes

    private suspend fun importInto(target: MemoryStore, zip: ByteArray): ImportResult =
        target.apply().invoke(target.prepare().invoke(zip))

    private suspend fun assertOpensEverywhere(snapshot: FinanceSnapshot) {
        val source = MemoryStore().also { it.load(snapshot) }
        val zip = exportOf(source)
        val onNew = MemoryStore().prepare().invoke(zip)
        assertEquals(0, onNew.issueTotal, onNew.issues.toString())
        val onSame = source.prepare().invoke(zip)
        assertEquals(0, onSame.issueTotal, onSame.issues.toString())
        assertEquals(0, onSame.summary.changed, onSame.summary.toString())
    }

    private fun accountOf(id: String, sigla: String, name: String = "Conta $id") = FinancialAccount(
        id = id, name = name, sigla = sigla, kind = AccountKind.CHECKING, openingBalanceCents = 0,
        openingDate = LocalDate(2026, 1, 1), createdAt = STAMP, updatedAt = STAMP,
    )

    private fun snapshotOf(vararg parts: Any) = FinanceSnapshot(
        parts.filterIsInstance<FinancialAccount>().map { StoredRecord(it) },
        parts.filterIsInstance<Category>().map { StoredRecord(it) },
        parts.filterIsInstance<TransactionSeries>().map { StoredRecord(it) },
        parts.filterIsInstance<FinancialTransaction>().map { StoredRecord(it) },
    )

    @Test
    fun aNewDeviceGetsTheWholeUsedDeviceBack() = runTest {
        val old = usedDevice()
        val zip = exportOf(old)
        val target = newDevice()
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        val result = target.apply().invoke(preview)
        assertIs<ImportResult.Imported>(result)
        assertEquals(
            emptyList(),
            ExchangeScenario.differences(old.snapshot(), target.snapshot(), CLOCK_NOW),
        )
    }

    @Test
    fun aRenamedDefaultCategoryWinsOverTheOneSeededOnTheNewDevice() = runTest {
        val renamed = Category(
            "category-food", "Comida", "CO", CategoryFlow.EXPENSE, DefaultCategory.FOOD.key, STAMP, STAMP.plus(1.days),
        )
        val zip = exportOf(MemoryStore().also { it.load(snapshotOf(renamed)) })
        val target = newDevice()
        importInto(target, zip)
        assertEquals("Comida", target.categories.getValue("category-food").value.name)
        assertEquals("CO", target.categories.getValue("category-food").value.sigla)
    }

    @Test
    fun aRepeatedSiglaOfADeletedCategoryDoesNotRefuseTheBackup() = runTest {
        val custom = Category("cat-cart", "Cartório", "CA", CategoryFlow.EXPENSE, null, STAMP, STAMP)
        val zip = exportOf(MemoryStore().also { it.load(snapshotOf(custom)) })
        val target = newDevice()
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        assertEquals("Cartório", target.categories.getValue("cat-cart").value.name)
        assertEquals(0, preview.summary.repeatedSiglas)
    }

    @Test
    fun anAccountCreatedBeforeImportingMayShareTheSiglaOfTheFile() = runTest {
        val zip = exportOf(MemoryStore().also { it.load(snapshotOf(accountOf("old", "NU", "Nubank"))) })
        val target = newDevice()
        target.accounts["new"] = StoredRecord(accountOf("new", "NU", "Nubank novo"))
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        assertEquals(2, target.accounts.size)
        assertEquals(1, preview.summary.repeatedSiglas)
    }

    @Test
    fun anAccountReplacedBySameSiglaOnTheSameDeviceComesBackWithoutRefusing() = runTest {
        val device = MemoryStore().also { it.load(snapshotOf(accountOf("first", "NU", "Nubank"))) }
        val zip = exportOf(device)
        device.accounts["first"] = StoredRecord(device.accounts.getValue("first").value, CLOCK_NOW)
        device.accounts["second"] = StoredRecord(accountOf("second", "NU", "Nubank segunda"))
        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.accounts.restored)
        assertEquals(1, preview.summary.repeatedSiglas)
        assertIs<ImportResult.Imported>(device.apply().invoke(preview))
    }

    private fun rentSeries(id: String) = TransactionSeries(
        id = id, kind = SeriesKind.MONTHLY, description = "Aluguel", accountId = "acc-1", categoryId = "cat-1",
        excludedFromTotals = false, amountCents = -100_000, installments = null,
        startDate = LocalDate(2026, 3, 5), endDate = null, dayOfMonth = 5, createdAt = STAMP, updatedAt = STAMP,
    )

    private suspend fun rentDevice(series: TransactionSeries = rentSeries("ser-end")): MemoryStore {
        val house = Category("cat-1", "Casa", "CS", CategoryFlow.EXPENSE, null, STAMP, STAMP)
        return MemoryStore().also {
            it.load(snapshotOf(accountOf("acc-1", "AA"), house, series))
            it.completeMonthlyAt()
        }
    }

    @Test
    fun monthlyOccurrencesDeletedOnTheOldDeviceDoNotComeBack() = runTest {
        val old = rentDevice()
        ExchangeScenario.deletedMonths.forEach { old.delete(ExchangeScenario.occurrenceId("ser-end", it)) }
        val live = old.snapshot().live().transactions.size
        val target = newDevice()
        importInto(target, exportOf(old))
        val alive = target.transactions.values.filter { it.deletedAt == null }.map { it.value }
        ExchangeScenario.deletedMonths.forEach { month ->
            assertTrue(alive.none { it.occurrenceMonth == month }, "$month came back")
        }
        assertEquals(live, alive.size)
    }

    @Test
    fun aDefaultCategoryChangedToTheOtherFlowIsExportedAndReadBack() = runTest {
        val changed = Category(
            "category-health", "Saúde", "SD", CategoryFlow.INCOME, DefaultCategory.HEALTH.key, STAMP, STAMP,
        )
        assertOpensEverywhere(snapshotOf(changed))
    }

    @Test
    fun datesBefore2000AreExportedAndReadBack() = runTest {
        val account = accountOf("old", "OL").copy(openingDate = LocalDate(1995, 3, 10))
        val tx = ExchangeScenario.usedDevice().transactions.first { it.value.id == "tx-ancient" }.value
        assertOpensEverywhere(snapshotOf(account, accountOf("acc-main", "CC"), tx))
    }

    @Test
    fun timestampsOfAnAheadOrBrokenClockAreExportedAndReadBack() = runTest {
        val future = ExchangeScenario.futureStamp
        val zero = Instant.fromEpochMilliseconds(0)
        val ahead = accountOf("ahead", "AH").copy(createdAt = future, updatedAt = future)
        val epoch = accountOf("epoch", "EP").copy(createdAt = zero, updatedAt = zero)
        assertOpensEverywhere(snapshotOf(ahead, epoch))
    }

    @Test
    fun aFutureTimestampIsReadAsNowInsteadOfRefusingTheFile() = runTest {
        val future = ExchangeScenario.futureStamp
        val ahead = accountOf("ahead", "AH").copy(createdAt = future, updatedAt = future)
        val zip = exportOf(MemoryStore().also { it.load(snapshotOf(ahead)) })
        val target = MemoryStore()
        assertIs<ImportResult.Imported>(importInto(target, zip))
        val account = target.accounts.getValue("ahead").value
        assertEquals(CLOCK_NOW, account.createdAt)
        assertEquals(CLOCK_NOW, account.updatedAt)
    }

    @Test
    fun deletedOccurrencesTravelWithoutValueOrDescription() = runTest {
        val old = rentDevice()
        ExchangeScenario.deletedMonths.forEach { old.delete(ExchangeScenario.occurrenceId("ser-end", it)) }
        val data = old.exportData()
        assertEquals(ExchangeScenario.deletedMonths.size, data.deletedOccurrences)
        val rows = readFiles(data.bytes).getValue(ExchangeFile.TRANSACTIONS)
        val marked = (1 until rows.size).filter { rows.cell(it, "deleted_at").isNotEmpty() }
        assertEquals(ExchangeScenario.deletedMonths.size, marked.size)
        marked.forEach { row ->
            listOf("type", "amount_cents", "date", "account_id", "category_id", "description", "created_at").forEach {
                assertEquals("", rows.cell(row, it), it)
            }
            assertEquals("ser-end", rows.cell(row, "series_id"))
        }
        val target = newDevice()
        val preview = target.prepare().invoke(data.bytes)
        assertEquals(ExchangeScenario.deletedMonths.size, preview.summary.deletedOccurrences)
        assertEquals(
            old.snapshot().live().transactions.size,
            preview.summary.transactions.created,
        )
    }

    @Test
    fun aDeletedMarkNeverDeletesALiveRowThatWasEdited() = runTest {
        val old = rentDevice()
        val march = ExchangeScenario.occurrenceId("ser-end", YearMonth(2026, 3))
        old.delete(march)
        val zip = exportOf(old)
        val target = rentDevice()
        val stored = target.transactions.getValue(march).value
        target.transactions[march] = StoredRecord(stored.copy(updatedAt = stored.createdAt + 1.seconds))
        importInto(target, zip)
        assertEquals(null, target.transactions.getValue(march).deletedAt)
    }

    @Test
    fun aDeletedMarkDeletesALiveRowThatWasGeneratedAndNeverEdited() = runTest {
        val old = rentDevice()
        val march = ExchangeScenario.occurrenceId("ser-end", YearMonth(2026, 3))
        old.delete(march)
        val zip = exportOf(old)
        val target = rentDevice()
        importInto(target, zip)
        assertNotNull(target.transactions.getValue(march).deletedAt)
    }

    @Test
    fun anExportThatDoesNotReadBackIsNotHandedOut() = runTest {
        val tx = ExchangeScenario.usedDevice().transactions.first { it.value.id == "tx-chars" }.value
        val huge = tx.copy(description = "x".repeat(FinanceExchange.MAX_FIELD_LENGTH + 1))
        val device = MemoryStore().also { it.load(snapshotOf(accountOf("acc-main", "CC"), huge)) }
        val result = device.export().invoke()
        assertIs<ExportResult.Failed>(result)
        assertTrue(result.issueTotal > 0)
        assertEquals(ImportIssueReason.InvalidText, result.issues.first().reason)
    }

    @Test
    fun controlCharactersAndHalfAnEmojiAreExportedAndReadBack() = runTest {
        val account = accountOf("chars", "CH", "Conta\tcom\u000Btab")
        val tx = ExchangeScenario.usedDevice().transactions.first { it.value.id == "tx-chars" }.value
        val nul = tx.copy(id = "tx-nul", description = "a\u0000b")
        val tabbed = tx.copy(id = "tx-tab", description = "fim com tab\t")
        assertOpensEverywhere(snapshotOf(account, accountOf("acc-main", "CC"), tx, nul, tabbed))
    }

    @Test
    fun aPreviewOfOneUserCannotBeAppliedToTheDatabaseOfAnother() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val zip = exportOf(source)
        val target = MemoryStore()
        val preview = target.prepare().invoke(zip)
        target.switchUser("user-b")
        val result = target.apply().invoke(preview)
        assertIs<ImportResult.Rejected>(result)
        assertTrue(target.transactions.isEmpty() && target.accounts.isEmpty() && target.categories.isEmpty())
        target.switchUser("user-a")
        assertTrue(target.transactions.isEmpty())
    }

    @Test
    fun endingTheRepetitionAfterTheBackupKeepsTheLaterOccurrencesDeleted() = runTest {
        val rent = rentSeries("ser-end")
        val device = rentDevice(rent)
        val zip = exportOf(device)
        val later = STAMP + 30.days
        device.series["ser-end"] = StoredRecord(rent.copy(endDate = LocalDate(2026, 9, 30), updatedAt = later))
        val after = device.transactions.values.filter { it.value.occurrenceMonth!! > YearMonth(2026, 9) }
        after.forEach { device.delete(it.value.id) }
        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.transactions.restored, preview.summary.toString())
        assertEquals(after.size, preview.summary.transactions.olderIgnored)
        importInto(device, zip)
        assertTrue(
            device.transactions.values.none {
                it.deletedAt == null && it.value.occurrenceMonth!! > YearMonth(2026, 9)
            },
        )
    }

    @Test
    fun aTransactionWhoseCategoryHasAnotherFlowComesInWithoutCategory() = runTest {
        val fromFile = Category("cat-x", "Extra", "EX", CategoryFlow.EXPENSE, null, STAMP, STAMP)
        val spent = FinancialTransaction(
            id = "tx-1", type = TransactionType.EXPENSE, amountCents = -5_000, date = LocalDate(2026, 4, 2),
            accountId = "acc-1", categoryId = "cat-x", createdAt = STAMP, updatedAt = STAMP,
        )
        val zip = exportOf(MemoryStore().also { it.load(snapshotOf(accountOf("acc-1", "AA"), fromFile, spent)) })
        val target = MemoryStore().also {
            val local = fromFile.copy(flow = CategoryFlow.INCOME, updatedAt = STAMP + 1.days)
            it.load(snapshotOf(accountOf("acc-1", "AA"), local))
        }
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.uncategorizedTransactions)
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        assertEquals(null, target.transactions.getValue("tx-1").value.categoryId)
        val again = target.prepare().invoke(zip)
        assertEquals(0, again.issueTotal, again.issues.toString())
        assertEquals(0, again.summary.changed, again.summary.toString())
        assertEquals(0, again.summary.uncategorizedTransactions)
    }

    @Test
    fun deletedEntriesOfACategoryThatChangedFlowComeBackWithoutCategory() = runTest {
        val custom = Category("cat-x", "Extra", "EX", CategoryFlow.EXPENSE, null, STAMP, STAMP)
        val spent = FinancialTransaction(
            id = "tx-1", type = TransactionType.EXPENSE, amountCents = -5_000, date = LocalDate(2026, 4, 2),
            accountId = "acc-1", categoryId = "cat-x", createdAt = STAMP, updatedAt = STAMP,
        )
        val device = MemoryStore().also { it.load(snapshotOf(accountOf("acc-1", "AA"), custom, spent)) }
        val zip = exportOf(device)
        device.delete("tx-1")
        device.categories["cat-x"] = StoredRecord(custom.copy(flow = CategoryFlow.INCOME, updatedAt = STAMP + 1.days))
        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.transactions.restored)
        assertEquals(1, preview.summary.uncategorizedTransactions)
        assertIs<ImportResult.Imported>(device.apply().invoke(preview))
        val back = device.transactions.getValue("tx-1")
        assertEquals(null, back.deletedAt)
        assertEquals(null, back.value.categoryId)
    }

    @Test
    fun aDateWithSlashesIsRefused() = runTest {
        val zip = exportOf(MemoryStore().also { it.load(sampleSnapshot()) })
        val edited = editFile(zip, ExchangeFile.TRANSACTIONS) { it.setCell(1, "date", "03/05/2026") }
        val preview = MemoryStore().prepare().invoke(edited)
        assertTrue(preview.issues.any { it.column == "date" && it.reason == ImportIssueReason.InvalidDate })
        val month = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val index = (1 until rows.size).first { rows.cell(it, "occurrence_month").isNotEmpty() }
            rows.setCell(index, "occurrence_month", "06/2026")
        }
        val monthPreview = MemoryStore().prepare().invoke(month)
        assertTrue(monthPreview.issues.any { it.column == "occurrence_month" })
    }

    private suspend fun seededRentDevice(series: TransactionSeries): MemoryStore {
        val house = Category("cat-1", "Casa", "CS", CategoryFlow.EXPENSE, null, STAMP, STAMP)
        return MemoryStore().also {
            it.seedDefaults()
            it.load(snapshotOf(accountOf("acc-1", "AA"), house, series))
            it.completeMonthlyAt()
        }
    }

    @Test
    fun anOlderBackupAfterTheLatestOneDoesNotRebuildTheOccurrencesAfterTheEnd() = runTest {
        val rent = rentSeries("ser-end")
        val device = seededRentDevice(rent)
        val older = exportOf(device)
        val end = LocalDate(2026, 9, 30)
        device.series["ser-end"] = StoredRecord(rent.copy(endDate = end, updatedAt = STAMP + 30.days))
        device.transactions.values.filter { it.value.date > end }.forEach { device.delete(it.value.id) }
        val latest = exportOf(device)
        val phone = newDevice()
        importInto(phone, latest)
        fun liveAfterEnd() = phone.transactions.values.count { it.deletedAt == null && it.value.date > end }
        assertEquals(0, liveAfterEnd())
        val preview = phone.prepare().invoke(older)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertIs<ImportResult.Imported>(phone.apply().invoke(preview))
        assertEquals(0, liveAfterEnd())
        assertEquals(end, phone.series.getValue("ser-end").value.endDate)
    }

    @Test
    fun aRepetitionWhoseCategoryChangedFlowComesInUnderOthers() = runTest {
        val device = seededRentDevice(rentSeries("ser-end"))
        val zip = exportOf(device)
        device.series["ser-end"] = StoredRecord(rentSeries("ser-end"), CLOCK_NOW)
        device.transactions.keys.toList().forEach { device.delete(it) }
        val house = device.categories.getValue("cat-1").value
        device.categories["cat-1"] = StoredRecord(house.copy(flow = CategoryFlow.INCOME, updatedAt = STAMP + 30.days))
        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.movedSeries)
        assertIs<ImportResult.Imported>(device.apply().invoke(preview))
        val others = device.categories.values.first { it.value.systemKey == DefaultCategory.OTHER_EXPENSE.key }
        assertEquals(others.value.id, device.series.getValue("ser-end").value.categoryId)
        assertEquals(0, device.prepare().invoke(zip).summary.series.changed)
    }

    @Test
    fun fixingTheCategoryFlowAfterTheWarningLetsTheSameFileLinkTheCategory() = runTest {
        val car = "category-${DefaultCategory.CAR.key}"
        val spent = FinancialTransaction(
            id = "tx-car", type = TransactionType.EXPENSE, amountCents = -5_000, date = LocalDate(2026, 4, 2),
            accountId = "acc-1", categoryId = car, createdAt = STAMP, updatedAt = STAMP,
        )
        val source = MemoryStore().also {
            it.seedDefaults()
            it.load(snapshotOf(accountOf("acc-1", "AA"), spent))
        }
        val zip = exportOf(source)
        val phone = newDevice()
        val stored = phone.categories.getValue(car).value
        phone.categories[car] = StoredRecord(stored.copy(flow = CategoryFlow.INCOME, updatedAt = CLOCK_NOW + 30.days))
        val first = phone.prepare().invoke(zip)
        assertEquals(1, first.summary.uncategorizedTransactions)
        assertIs<ImportResult.Imported>(phone.apply().invoke(first))
        assertEquals(null, phone.transactions.getValue("tx-car").value.categoryId)
        phone.categories[car] = StoredRecord(stored.copy(updatedAt = CLOCK_NOW + 60.days))
        val second = phone.prepare().invoke(zip)
        assertEquals(0, second.issueTotal, second.issues.toString())
        assertEquals(1, second.summary.transactions.updated)
        assertIs<ImportResult.Imported>(phone.apply().invoke(second))
        assertEquals(car, phone.transactions.getValue("tx-car").value.categoryId)
    }
}
