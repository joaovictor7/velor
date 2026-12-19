package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.measureTime

class ExchangeTest {

    private suspend fun exported(source: MemoryStore = MemoryStore().also { it.load(sampleSnapshot()) }) =
        source.export().invoke().bytes

    private suspend fun importInto(target: MemoryStore, zip: ByteArray): ImportResult {
        val preview = target.prepare().invoke(zip)
        return target.apply().invoke(preview)
    }

    @Test
    fun everyKindOfRecordGoesAndComesBackExactly() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val data = source.export().invoke()
        assertFalse(data.encrypted)
        assertEquals("velor-2026-12-19.zip", data.fileName)
        assertEquals(sampleSnapshot().transactions.size, data.transactions)
        val target = MemoryStore()
        val preview = target.prepare().invoke(data.bytes)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(sampleSnapshot().transactions.size, preview.summary.transactions.created)
        assertTrue(preview.canImport)
        val result = target.apply().invoke(preview)
        assertIs<ImportResult.Imported>(result)
        assertFalse(result.changedSincePreview)
        assertSameLive(sampleSnapshot(), target.snapshot())
        assertEquals(1, target.completions)
    }

    @Test
    fun exportedTextIsGuardedAgainstFormulas() = runTest {
        val files = readFiles(exported())
        val transactions = files.getValue(ExchangeFile.TRANSACTIONS)
        val descriptions = transactions.drop(1).map { it.cell(transactions, "description") }
        assertContains(descriptions, "'=HYPERLINK(\"http://x\")")
        assertContains(descriptions, "''=x")
        assertTrue(files.getValue(ExchangeFile.ACCOUNTS).drop(1).any { it[2] == "'=SOMA(A1)" })
        assertEquals("-99", transactions.drop(1).first { it.cell(transactions, "id") == "tx-0" }.cell(transactions, "amount_cents"))
        val bytes = readExchangeZip(exported()).files.getValue(ExchangeFile.ACCOUNTS)
        assertEquals(0xEF.toByte(), bytes[0])
        assertTrue(bytes.decodeToString().contains("\r\n"))
    }

    private fun List<String>.cell(table: List<List<String>>, column: String) = this[table.first().indexOf(column)]

    @Test
    fun importingTheSameFileAgainChangesNothing() = runTest {
        val target = MemoryStore()
        val zip = exported()
        importInto(target, zip)
        val before = target.snapshot()
        repeat(2) {
            val preview = target.prepare().invoke(zip)
            assertEquals(0, preview.summary.changed)
            assertFalse(preview.canImport)
            assertEquals(sampleSnapshot().transactions.size, preview.summary.transactions.unchanged)
            val result = target.apply().invoke(preview)
            assertEquals(0, assertIs<ImportResult.Imported>(result).summary.changed)
        }
        assertSameLive(before, target.snapshot())
        assertEquals(1, target.completions)
    }

    @Test
    fun aRowDeletedInTheAppComesBackWithTheFileContent() = runTest {
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        val zip = exported()
        target.delete("tx-3")
        val preview = target.prepare().invoke(zip)
        assertEquals(1, preview.summary.transactions.restored)
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        val back = target.transactions.getValue("tx-3")
        assertEquals(null, back.deletedAt)
        assertEquals(sampleSnapshot().transactions.first { it.value.id == "tx-3" }.value.description, back.value.description)
        assertEquals(CLOCK_NOW, back.value.updatedAt)
    }

    @Test
    fun theMoreRecentChangeWinsAndNothingIsEverDeleted() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val zip = exported(source)
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        val newer = target.transactions.getValue("tx-1").value.copy(description = "local novo", updatedAt = STAMP.plusMinutes(5))
        target.transactions["tx-1"] = StoredRecord(newer)
        val older = target.transactions.getValue("tx-2").value.copy(description = "local velho", updatedAt = STAMP.plusMinutes(-5))
        target.transactions["tx-2"] = StoredRecord(older)
        val extra = target.transactions.getValue("tx-4").value.copy(id = "only-here")
        target.transactions["only-here"] = StoredRecord(extra)
        val preview = target.prepare().invoke(zip)
        assertEquals(1, preview.summary.transactions.olderIgnored)
        assertEquals(1, preview.summary.transactions.updated)
        target.apply().invoke(preview)
        assertEquals("local novo", target.transactions.getValue("tx-1").value.description)
        assertEquals(sampleSnapshot().transactions.first { it.value.id == "tx-2" }.value.description, target.transactions.getValue("tx-2").value.description)
                assertNotNull(target.transactions["only-here"])
    }

    @Test
    fun sameTimestampWithDifferentContentIsAnErrorAndWritesNothing() = runTest {
        val zip = exported()
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        target.transactions["tx-1"] = StoredRecord(target.transactions.getValue("tx-1").value.copy(description = "outra"))
        val before = target.snapshot().transactions.map { it.value }
        val preview = target.prepare().invoke(zip)
        val issue = preview.issues.single()
        assertEquals(ImportIssueReason.SameTimestampDifferentContent, issue.reason)
        assertEquals(ExchangeFile.TRANSACTIONS, issue.file)
        assertFalse(preview.canImport)
        assertIs<ImportResult.Rejected>(target.apply().invoke(preview))
        assertEquals(before, target.snapshot().transactions.map { it.value })
    }

    @Test
    fun oneBadRowStopsEverythingWithFileRowAndReason() = runTest {
        val zip = exported()
        val edited = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            rows.setCell(3, "date", "31/02/2026").setCell(5, "amount_cents", "").setCell(2, "type", "TRANSFERENCIA")
        }
        val target = MemoryStore()
        val preview = target.prepare().invoke(edited)
        val found = preview.issues.map { Triple(it.row, it.column, it.reason) }.toSet()
        assertTrue(Triple(4, "date", ImportIssueReason.InvalidDate) in found, found.toString())
        assertTrue(Triple(6, "amount_cents", ImportIssueReason.MissingValue) in found, found.toString())
        assertTrue(Triple(3, "type", ImportIssueReason.InvalidChoice) in found, found.toString())
        assertFalse(preview.canImport)
        assertIs<ImportResult.Rejected>(target.apply().invoke(preview))
        assertTrue(target.transactions.isEmpty() && target.accounts.isEmpty())
    }

    @Test
    fun aFileEditedInASpreadsheetIsStillAccepted() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val zip = exported(source)
        val edited = rebuild(zip) { file, rows ->
            val reordered = rows.map { it.reversed() + (if (it === rows.first()) "comentario" else "x") }
            val dated = if (file == ExchangeFile.TRANSACTIONS) {
                val dateColumn = reordered.first().indexOf("date")
                reordered.mapIndexed { index, cells ->
                    if (index == 0) cells else cells.toMutableList().also { it[dateColumn] = it[dateColumn].let { iso -> "${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)}" } }
                }
            } else {
                reordered
            }
            renderCsv(dated.map { it.map { cell -> cell.replace("\r\n", "\n") } }, delimiter = ',', lineEnd = "\n", bom = false)
        }
        val renamed = readExchangeZip(edited).files.entries.map { "dados/${it.key.entryName.uppercase()}" to it.value }
        val preview = MemoryStore().also { it.load(sampleSnapshot()) }.prepare().invoke(writeZip(renamed))
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed, preview.summary.toString())
        assertEquals(4, preview.ignoredColumns)
    }

    @Test
    fun ambiguousOrBrokenFilesGiveClearErrors() = runTest {
        val zip = exported()
        val target = MemoryStore()
        val future = rebuild(zip) { file, rows -> renderCsv(if (file == ExchangeFile.ACCOUNTS) rows.mapIndexed { i, r -> if (i == 0) r else r.toMutableList().also { c -> c[0] = "2" } } else rows) }
        val futurePreview = target.prepare().invoke(future)
        val futureIssue = futurePreview.issues.single()
        assertEquals(ImportIssueReason.UnsupportedFormatVersion, futureIssue.reason)
        assertEquals(2L, futureIssue.number)
        val missingFile = writeZip(readFiles(zip).filterKeys { it != ExchangeFile.SERIES }.map { (f, rows) -> f.entryName to renderCsv(rows) })
        assertEquals(ImportIssueReason.MissingFile, target.prepare().invoke(missingFile).issues.single().reason)
        val noColumn = editFile(zip, ExchangeFile.CATEGORIES) { rows -> rows.map { it.drop(1) } }
        assertEquals(ImportIssueReason.MissingColumn, target.prepare().invoke(noColumn).issues.first().reason)
        val duplicated = editFile(zip, ExchangeFile.CATEGORIES) { rows -> rows.map { it + it[1] }.mapIndexed { i, r -> if (i == 0) r else r } }
        assertEquals(ImportIssueReason.DuplicateColumn, target.prepare().invoke(duplicated).issues.first().reason)
        val latin = rebuild(zip) { file, rows -> if (file == ExchangeFile.CATEGORIES) byteArrayOf(0x66, 0xE9.toByte(), 0x0A) else renderCsv(rows) }
        assertEquals(ImportIssueReason.NotUtf8, target.prepare().invoke(latin).issues.single().reason)
        val big = ByteArray(FinanceExchange.MAX_ARCHIVE_BYTES + 1)
        assertEquals(ImportIssueReason.ArchiveTooLarge, target.prepare().invoke(big).issues.single().reason)
        assertEquals(ImportIssueReason.NotAZip, target.prepare().invoke(ByteArray(10)).issues.single().reason)
    }

    @Test
    fun aSystemCategoryFromAnotherInstallationIsNotDuplicated() = runTest {
        val target = MemoryStore()
        val local = DefaultCategory.entries.map {
            Category("category-${it.key}", "Padrão ${it.key}", it.sigla, it.flow, it.key, STAMP, STAMP.plusMinutes(-1))
        }
        local.forEach { target.categories[it.id] = StoredRecord(it) }
        target.accounts["acc-1"] = StoredRecord(sampleSnapshot().accounts[1].value)
        val foreign = sampleSnapshot()
        val renamed = FinanceSnapshot(
            foreign.accounts,
            foreign.categories.map { StoredRecord(if (it.value.systemKey == "food") it.value.copy(id = "foreign-food") else it.value) },
            emptyList(),
            foreign.transactions.filter { it.value.seriesId == null }.map {
                StoredRecord(if (it.value.categoryId == "category-food") it.value.copy(categoryId = "foreign-food") else it.value)
            },
        )
        val source = MemoryStore().also { it.load(renamed) }
        val preview = target.prepare().invoke(exported(source))
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.systemCategoriesMapped)
        target.apply().invoke(preview)
        assertEquals(DefaultCategory.entries.size + 1, target.categories.size)
        assertEquals(null, target.categories["foreign-food"])
        assertTrue(target.transactions.values.any { it.value.categoryId == "category-food" })
        assertTrue(target.transactions.values.none { it.value.categoryId == "foreign-food" })
    }

    @Test
    fun theDatabaseChangingAfterThePreviewIsRecountedInsideTheTransaction() = runTest {
        val zip = exported()
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        target.transactions["tx-1"] = StoredRecord(target.transactions.getValue("tx-1").value.copy(description = "velho", updatedAt = STAMP.plusMinutes(-9)))
        val preview = target.prepare().invoke(zip)
        assertEquals(1, preview.summary.transactions.updated)
        target.transactions["tx-1"] = StoredRecord(target.transactions.getValue("tx-1").value.copy(description = "agora", updatedAt = STAMP.plusMinutes(9)))
        val result = assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        assertTrue(result.changedSincePreview)
        assertEquals("agora", target.transactions.getValue("tx-1").value.description)
        val withoutAccount = editFile(zip, ExchangeFile.ACCOUNTS) { rows -> rows.filter { it[1] != "acc-1" } }
        val rejectedPreview = MemoryStore().prepare().invoke(withoutAccount)
        assertTrue(rejectedPreview.issues.all { it.reason == ImportIssueReason.UnknownAccount }, rejectedPreview.issues.toString())
        assertFalse(rejectedPreview.canImport)
    }

    @Test
    fun hostileValuesAreRejectedWithoutGuessing() = runTest {
        val zip = exported()
        val cases = listOf(
            Triple(ExchangeFile.ACCOUNTS, "opening_balance_cents", "1e3") to ImportIssueReason.InvalidNumber,
            Triple(ExchangeFile.ACCOUNTS, "opening_balance_cents", "999999999999999") to ImportIssueReason.AmountOutOfRange,
            Triple(ExchangeFile.ACCOUNTS, "kind", "BANCO") to ImportIssueReason.InvalidChoice,
            Triple(ExchangeFile.ACCOUNTS, "id", "../../x") to ImportIssueReason.InvalidId,
            Triple(ExchangeFile.ACCOUNTS, "name", "a\u0001b") to ImportIssueReason.InvalidText,
            Triple(ExchangeFile.ACCOUNTS, "updated_at", "2026-12-19T12:00:00") to ImportIssueReason.InvalidTimestamp,
            Triple(ExchangeFile.ACCOUNTS, "updated_at", "2031-01-01T00:00:00.000Z") to ImportIssueReason.TimestampInFuture,
            Triple(ExchangeFile.ACCOUNTS, "opening_date", "9999-12-31") to ImportIssueReason.DateOutOfRange,
            Triple(ExchangeFile.ACCOUNTS, "include_in_total", "talvez") to ImportIssueReason.InvalidBoolean,
        )
        cases.forEach { (where, expected) ->
            val (file, column, value) = where
            val edited = editFile(zip, file) { it.setCell(1, column, value) }
            val issues = MemoryStore().prepare().invoke(edited).issues
            assertTrue(issues.any { it.reason == expected && it.column == column }, "$column: $issues")
        }
    }

    @Test
    fun textOfTheFileNeverReachesToString() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val data = source.export().invoke()
        val preview = MemoryStore().prepare().invoke(data.bytes)
        val everything = listOf(data.toString(), preview.toString(), sampleSnapshot().toString(), source.snapshot().accounts.first().toString())
        everything.forEach {
            assertFalse(it.contains("Açaí") || it.contains("HYPERLINK") || it.contains("SOMA"), it)
        }
        val issue = ImportIssue(ExchangeFile.ACCOUNTS, 2, "name", ImportIssueReason.InvalidText).toString()
        assertFalse(issue.contains("Açaí"))
    }

    @Test
    fun fiveThousandTransactionsRoundTripFast() = runTest {
        val base = sampleSnapshot()
        val extra = List(5_000) { index ->
            FinancialTransaction(
                id = "bulk-$index", type = TransactionType.EXPENSE, amountCents = -(index + 1L), date = LocalDate(2026, 1 + index % 12, 1 + index % 28),
                settledOn = if (index % 2 == 0) LocalDate(2026, 1 + index % 12, 1 + index % 28) else null, accountId = "acc-1",
                categoryId = "category-food", description = "Lançamento número $index, com \"aspas\"; e = fórmula", createdAt = STAMP, updatedAt = STAMP,
            )
        }
        val big = FinanceSnapshot(base.accounts, base.categories, base.series, base.transactions + extra.map { StoredRecord(it) })
        val source = MemoryStore().also { it.load(big) }
        val target = MemoryStore()
        lateinit var data: ExportedData
        val exportTime = measureTime { data = source.export().invoke() }
        lateinit var preview: ImportPreview
        val prepareTime = measureTime { preview = target.prepare().invoke(data.bytes) }
        val applyTime = measureTime { assertIs<ImportResult.Imported>(target.apply().invoke(preview)) }
        println("EXCHANGE_5K bytes=${data.bytes.size} export=$exportTime prepare=$prepareTime apply=$applyTime")
        assertSameLive(big, target.snapshot())
        assertTrue(exportTime + prepareTime + applyTime < 2.minutes)
    }

    private fun Instant.plusMinutes(value: Int) = this + value.minutes

    @Test
    fun foreignFileWithSameIdsOnlyMergesByTimestamp() = runTest {
        val zip = exported()
        val other = MemoryStore().also { it.load(sampleSnapshot()) }
        val account = other.accounts.getValue("acc-0").value
        other.accounts["acc-0"] = StoredRecord(account.copy(name = "Outro nome", updatedAt = STAMP.plusMinutes(60)))
        val preview = other.prepare().invoke(zip)
        assertEquals(1, preview.summary.accounts.olderIgnored)
        assertEquals(0, preview.summary.changed)
        assertTrue(CategoryFlow.EXPENSE != CategoryFlow.INCOME)
    }
}
