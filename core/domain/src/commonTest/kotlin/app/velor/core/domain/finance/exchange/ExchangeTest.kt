package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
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
import kotlinx.datetime.YearMonth

class ExchangeTest {

    private suspend fun exported(source: MemoryStore = MemoryStore().also { it.load(sampleSnapshot()) }) =
        source.exportData().bytes

    private suspend fun importInto(target: MemoryStore, zip: ByteArray): ImportResult {
        val preview = target.prepare().invoke(zip)
        return target.apply().invoke(preview)
    }

    @Test
    fun everyKindOfRecordGoesAndComesBackExactly() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val data = source.exportData()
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
        val first = transactions.drop(1).first { it.cell(transactions, "id") == "tx-0" }
        assertEquals("-99", first.cell(transactions, "amount_cents"))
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
        assertEquals(sampleDescription("tx-3"), back.value.description)
        assertEquals(CLOCK_NOW, back.value.updatedAt)
    }

    @Test
    fun theMoreRecentChangeWinsAndNothingIsEverDeleted() = runTest {
        val source = MemoryStore().also { it.load(sampleSnapshot()) }
        val zip = exported(source)
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        val newer = target.transactions.getValue("tx-1").value
            .copy(description = "local novo", updatedAt = STAMP.plusMinutes(5))
        target.transactions["tx-1"] = StoredRecord(newer)
        val older = target.transactions.getValue("tx-2").value
            .copy(description = "local velho", updatedAt = STAMP.plusMinutes(-5))
        target.transactions["tx-2"] = StoredRecord(older)
        val extra = target.transactions.getValue("tx-4").value.copy(id = "only-here")
        target.transactions["only-here"] = StoredRecord(extra)
        val preview = target.prepare().invoke(zip)
        assertEquals(1, preview.summary.transactions.olderIgnored)
        assertEquals(1, preview.summary.transactions.updated)
        target.apply().invoke(preview)
        assertEquals("local novo", target.transactions.getValue("tx-1").value.description)
        assertEquals(sampleDescription("tx-2"), target.transactions.getValue("tx-2").value.description)
        assertNotNull(target.transactions["only-here"])
    }

    @Test
    fun sameTimestampWithDifferentContentIsAnErrorAndWritesNothing() = runTest {
        val zip = exported()
        val target = MemoryStore().also { it.load(sampleSnapshot()) }
        target.transactions["tx-1"] = StoredRecord(
            target.transactions.getValue("tx-1").value.copy(description = "outra"),
        )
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
        val edited = rebuild(zip) { _, rows ->
            val reordered = rows.map { it.reversed() + (if (it === rows.first()) "comentario" else "x") }
            val unixLines = reordered.map { it.map { cell -> cell.replace("\r\n", "\n") } }
            renderCsv(unixLines, delimiter = ',', lineEnd = "\n", bom = false)
        }
        val renamed = readExchangeZip(edited).files.entries.map { "dados/${it.key.entryName.uppercase()}" to it.value }
        val preview = MemoryStore().also { it.load(sampleSnapshot()) }.prepare().invoke(writeZip(renamed))
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed, preview.summary.toString())
        assertEquals(4, preview.ignoredColumns)
    }

    @Test
    fun anyMissingColumnIsAnErrorThatNamesIt() = runTest {
        val zip = exported()

        ExchangeFile.entries.forEach { target ->
            target.columns.forEach { column ->
                val edited = editFile(zip, target) { rows ->
                    val index = rows.first().indexOf(column)
                    rows.map { row -> row.filterIndexed { position, _ -> position != index } }
                }

                val preview = MemoryStore().prepare().invoke(edited)

                val issue = preview.issues.single()
                assertEquals(ImportIssueReason.MissingColumn, issue.reason, "$target $column")
                assertEquals(column, issue.column)
                assertFalse(preview.canImport)
            }
        }
    }

    @Test
    fun anyOtherFormatNumberIsRefused() = runTest {
        val old = rebuild(exported()) { _, rows ->
            renderCsv(rows.mapIndexed { i, r -> if (i == 0) r else listOf("2") + r.drop(1) })
        }

        val preview = MemoryStore().prepare().invoke(old)

        assertFalse(preview.canImport)
        assertTrue(preview.issues.all { it.reason == ImportIssueReason.UnsupportedFormatVersion })
    }

    @Test
    fun ambiguousOrBrokenFilesGiveClearErrors() = runTest {
        val zip = exported()
        val target = MemoryStore()
        val future = rebuild(zip) { file, rows ->
            val edited = rows.mapIndexed { i, r -> if (i == 0) r else r.toMutableList().also { c -> c[0] = "2" } }
            renderCsv(if (file == ExchangeFile.ACCOUNTS) edited else rows)
        }
        val futurePreview = target.prepare().invoke(future)
        val futureIssue = futurePreview.issues.single()
        assertEquals(ImportIssueReason.UnsupportedFormatVersion, futureIssue.reason)
        assertEquals(2L, futureIssue.number)
        val withoutSeries = readFiles(zip).filterKeys { it != ExchangeFile.SERIES }
        val missingFile = writeZip(withoutSeries.map { (file, rows) -> file.entryName to renderCsv(rows) })
        assertEquals(ImportIssueReason.MissingFile, target.prepare().invoke(missingFile).issues.single().reason)
        val noColumn = editFile(zip, ExchangeFile.CATEGORIES) { rows -> rows.map { it.drop(1) } }
        assertEquals(ImportIssueReason.MissingColumn, target.prepare().invoke(noColumn).issues.first().reason)
        val duplicated = editFile(zip, ExchangeFile.CATEGORIES) { rows -> rows.map { it + it[1] } }
        assertEquals(ImportIssueReason.DuplicateColumn, target.prepare().invoke(duplicated).issues.first().reason)
        val latin = rebuild(zip) { file, rows ->
            if (file == ExchangeFile.CATEGORIES) byteArrayOf(0x66, 0xE9.toByte(), 0x0A) else renderCsv(rows)
        }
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
            foreign.categories.map {
                StoredRecord(if (it.value.systemKey == "food") it.value.copy(id = "foreign-food") else it.value)
            },
            emptyList(),
            foreign.transactions.filter { it.value.seriesId == null }.map {
                val moved = it.value.categoryId == "category-food"
                StoredRecord(if (moved) it.value.copy(categoryId = "foreign-food") else it.value)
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
        target.edit("tx-1", description = "velho", updatedAt = STAMP.plusMinutes(-9))
        val preview = target.prepare().invoke(zip)
        assertEquals(1, preview.summary.transactions.updated)
        target.edit("tx-1", description = "agora", updatedAt = STAMP.plusMinutes(9))
        val result = assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        assertTrue(result.changedSincePreview)
        assertEquals("agora", target.transactions.getValue("tx-1").value.description)
        val withoutAccount = editFile(zip, ExchangeFile.ACCOUNTS) { rows -> rows.filter { it[1] != "acc-1" } }
        val rejectedPreview = MemoryStore().prepare().invoke(withoutAccount)
        val reasons = rejectedPreview.issues
        assertTrue(reasons.all { it.reason == ImportIssueReason.UnknownAccount }, reasons.toString())
        assertFalse(rejectedPreview.canImport)
    }

    @Test
    fun hostileValuesAreRejectedWithoutGuessing() = runTest {
        val zip = exported()
        val cases = listOf(
            Triple(ExchangeFile.ACCOUNTS, "opening_balance_cents", "1e3") to ImportIssueReason.InvalidNumber,
            Triple(ExchangeFile.ACCOUNTS, "opening_balance_cents", "999999999999999") to
                ImportIssueReason.AmountOutOfRange,
            Triple(ExchangeFile.ACCOUNTS, "kind", "BANCO") to ImportIssueReason.InvalidChoice,
            Triple(ExchangeFile.ACCOUNTS, "id", "../../x") to ImportIssueReason.InvalidId,
            Triple(ExchangeFile.ACCOUNTS, "updated_at", "2026-12-19T12:00:00") to ImportIssueReason.InvalidTimestamp,
            Triple(ExchangeFile.ACCOUNTS, "created_at", "1899-12-31T00:00:00.000Z") to ImportIssueReason.DateOutOfRange,
            Triple(ExchangeFile.ACCOUNTS, "opening_date", "05/03/2026") to ImportIssueReason.InvalidDate,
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
        val data = source.exportData()
        val preview = MemoryStore().prepare().invoke(data.bytes)
        val everything = listOf(
            data.toString(), preview.toString(), sampleSnapshot().toString(),
            source.snapshot().accounts.first().toString(),
        )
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
                id = "bulk-$index", type = TransactionType.EXPENSE, amountCents = -(index + 1L),
                date = LocalDate(2026, 1 + index % 12, 1 + index % 28),
                settled = index % 2 == 0,
                accountId = "acc-1", categoryId = "category-food",
                description = "Lançamento número $index, com \"aspas\"; e = fórmula",
                createdAt = STAMP, updatedAt = STAMP,
            )
        }
        val big = FinanceSnapshot(
            base.accounts, base.categories, base.series, base.transactions + extra.map { StoredRecord(it) },
        )
        val source = MemoryStore().also { it.load(big) }
        val target = MemoryStore()
        lateinit var data: ExportedData
        val exportTime = measureTime { data = source.exportData() }
        lateinit var preview: ImportPreview
        val prepareTime = measureTime { preview = target.prepare().invoke(data.bytes) }
        val applyTime = measureTime { assertIs<ImportResult.Imported>(target.apply().invoke(preview)) }
        println("EXCHANGE_5K bytes=${data.bytes.size} export=$exportTime prepare=$prepareTime apply=$applyTime")
        assertSameLive(big, target.snapshot())
        assertTrue(exportTime + prepareTime + applyTime < 2.minutes)
    }

    private fun Instant.plusMinutes(value: Int) = this + value.minutes

    private fun sampleDescription(id: String) =
        sampleSnapshot().transactions.first { it.value.id == id }.value.description

    private fun MemoryStore.edit(id: String, description: String, updatedAt: Instant) {
        val row = transactions.getValue(id).value
        transactions[id] = StoredRecord(row.copy(description = description, updatedAt = updatedAt))
    }

    @Test
    fun foreignFileWithSameIdsOnlyMergesByTimestamp() = runTest {
        val zip = exported()
        val other = MemoryStore().also { it.load(sampleSnapshot()) }
        val account = other.accounts.getValue("acc-0").value
        other.accounts["acc-0"] = StoredRecord(account.copy(name = "Outro nome", updatedAt = STAMP.plusMinutes(60)))
        val preview = other.prepare().invoke(zip)
        assertEquals(1, preview.summary.accounts.olderIgnored)
        assertEquals(0, preview.summary.changed)
    }

    @Test
    fun aPaymentDatedInTheFutureGoesAndComesBack() = runTest {
        val sample = sampleSnapshot()
        val ahead = LocalDate(2027, 2, 10)
        val snapshot = FinanceSnapshot(
            sample.accounts,
            sample.categories,
            sample.series,
            sample.transactions.map {
                if (it.value.id == "inst-2") StoredRecord(it.value.copy(date = ahead, settled = true)) else it
            },
        )
        val source = MemoryStore().also { it.load(snapshot) }
        val target = MemoryStore()

        val result = importInto(target, exported(source))

        assertIs<ImportResult.Imported>(result)
        assertSameLive(snapshot, target.snapshot())
    }

    private fun yearlySnapshot(endDate: LocalDate? = null): FinanceSnapshot {
        val base = sampleSnapshot()
        fun yearly(id: String, start: LocalDate, end: LocalDate?) = base.series.first().value.copy(
            id = id, kind = SeriesKind.YEARLY, startDate = start, endDate = end, dayOfMonth = start.day,
        )
        val template = base.transactions.first { it.value.id == "occ-ser-m-2026-06" }.value
        fun row(series: String, year: Int, month: Int, deleted: Boolean = false) = StoredRecord(
            template.copy(
                id = "occ-$series-$year-$month", seriesId = series, date = LocalDate(year, month, 5),
                occurrenceMonth = YearMonth(year, month),
            ),
            if (deleted) CLOCK_NOW else null,
        )
        return FinanceSnapshot(
            base.accounts,
            base.categories,
            listOf(
                StoredRecord(yearly("ser-open", LocalDate(2025, 3, 5), endDate)),
                StoredRecord(yearly("ser-ended", LocalDate(2024, 6, 5), LocalDate(2026, 6, 30))),
            ),
            listOf(
                row("ser-open", 2025, 3),
                row("ser-open", 2026, 3, deleted = true),
                row("ser-open", 2027, 3),
                row("ser-ended", 2024, 6),
                row("ser-ended", 2025, 6, deleted = true),
                row("ser-ended", 2026, 6),
            ),
        )
    }

    @Test
    fun yearlySeriesGoAndComeBackWithTheirDeletedAndEndedOccurrences() = runTest {
        val source = MemoryStore().also { it.load(yearlySnapshot()) }
        val target = MemoryStore()

        val preview = target.prepare().invoke(source.exportData().bytes)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(2, preview.summary.deletedOccurrences)
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))

        assertEquals(source.series.values.map { it.value }.toSet(), target.series.values.map { it.value }.toSet())
        // The completer adds the second yearly one ahead of the open repetition.
        assertEquals(source.transactions.keys + "occ-ser-open-2028-03", target.transactions.keys)
        assertEquals(
            setOf("occ-ser-open-2026-3", "occ-ser-ended-2025-6"),
            target.transactions.values.filter { it.deletedAt != null }.map { it.value.id }.toSet(),
        )
    }

    @Test
    fun aPendingYearlyOccurrenceAfterTheStoredEndDoesNotComeBack() = runTest {
        val source = MemoryStore().also { it.load(yearlySnapshot()) }
        val target = MemoryStore().also { it.load(yearlySnapshot(endDate = LocalDate(2026, 3, 31))) }
        target.transactions.remove("occ-ser-open-2027-3")
        val row = target.series.getValue("ser-open").value
        target.series["ser-open"] = StoredRecord(row.copy(updatedAt = CLOCK_NOW))

        importInto(target, source.exportData().bytes)

        assertFalse("occ-ser-open-2027-3" in target.transactions)
    }


    @Test
    fun anOccurrenceWithAMovedDateIsDecidedByItsScheduledDayInAnEndedRepetition() = runTest {
        suspend fun comesBack(end: LocalDate, movedTo: LocalDate): Boolean {
            val source = MemoryStore().also { it.load(yearlySnapshot()) }
            val moved = source.transactions.getValue("occ-ser-open-2027-3")
            source.transactions["occ-ser-open-2027-3"] = StoredRecord(moved.value.copy(date = movedTo))
            val target = MemoryStore().also { it.load(yearlySnapshot(endDate = end)) }
            target.transactions.remove("occ-ser-open-2027-3")
            val row = target.series.getValue("ser-open").value
            target.series["ser-open"] = StoredRecord(row.copy(updatedAt = CLOCK_NOW))

            importInto(target, source.exportData().bytes)

            return "occ-ser-open-2027-3" in target.transactions
        }

        assertTrue(comesBack(end = LocalDate(2027, 3, 31), movedTo = LocalDate(2027, 4, 10)))
        assertFalse(comesBack(end = LocalDate(2026, 3, 31), movedTo = LocalDate(2026, 3, 20)))
    }
}
