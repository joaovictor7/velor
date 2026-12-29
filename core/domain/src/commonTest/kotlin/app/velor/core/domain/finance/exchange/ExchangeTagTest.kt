package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.TransactionType
import kotlin.time.Duration.Companion.days
import app.velor.core.domain.finance.model.Tag
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val TRIP = Tag("tag-trip", "Viagem França 2026", STAMP, STAMP)
private val WORK = Tag("tag-work", "=Trabalho", STAMP, STAMP)

class ExchangeTagTest {

    private fun tagged(vararg deletedTags: String): MemoryStore = MemoryStore().also { store ->
        store.load(sampleSnapshot())
        listOf(TRIP, WORK).forEach {
            store.tags[it.id] = StoredRecord(it, STAMP.takeIf { _ -> it.id in deletedTags })
        }
        store.setTags("tx-0", listOf(TRIP.id, WORK.id))
        store.series["ser-m"] = StoredRecord(store.series.getValue("ser-m").value.copy(tagIds = listOf(TRIP.id)))
    }

    private fun MemoryStore.setTags(id: String, tagIds: List<String>) {
        transactions[id] = StoredRecord(transactions.getValue(id).value.copy(tagIds = tagIds))
    }

    private suspend fun zipOf(store: MemoryStore) = store.exportData().bytes

    @Test
    fun tagsAndTheirLinksGoAndComeBack() = runTest {
        val source = tagged()
        val data = source.exportData()
        assertEquals(2, data.tags)
        val target = MemoryStore()

        val preview = target.prepare().invoke(data.bytes)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(2, preview.summary.tags.created)
        target.apply().invoke(preview)

        assertSameLive(source.snapshot(), target.snapshot())
    }

    @Test
    fun theFileJoinsTheIdsWithABar() = runTest {
        val files = readFiles(zipOf(tagged()))
        val rows = files.getValue(ExchangeFile.TRANSACTIONS)
        val row = rows.indexOfFirst { it[rows.first().indexOf("id")] == "tx-0" }

        assertEquals("tag-trip|tag-work", rows.cell(row, "tag_ids"))
    }

    @Test
    fun deletedTagsAndTheirIdsStayOutOfTheFile() = runTest {
        val source = tagged(WORK.id)
        val data = source.exportData()
        val files = readFiles(data.bytes)

        assertEquals(1, data.tags)
        assertEquals(2, files.getValue(ExchangeFile.TAGS).size)
        assertFalse(files.values.any { rows -> rows.any { row -> row.any { WORK.id in it } } })
    }

    @Test
    fun importingYourOwnBackupKeepsTheHiddenIds() = runTest {
        val source = tagged(WORK.id)

        val preview = source.prepare().invoke(zipOf(source))

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed, preview.summary.toString())
        assertEquals(listOf(TRIP.id, WORK.id), source.transactions.getValue("tx-0").value.tagIds)
    }

    @Test
    fun aTagThatTheFileDoesNotHaveIsRefused() = runTest {
        val edited = editFile(zipOf(tagged()), ExchangeFile.TAGS) { rows -> listOf(rows.first()) }

        val preview = MemoryStore().prepare().invoke(edited)

        assertTrue(preview.issues.isNotEmpty())
        assertTrue(preview.issues.all { it.reason == ImportIssueReason.UnknownTag }, preview.issues.toString())
        assertTrue(preview.issues.all { it.column == "tag_ids" })
        assertFalse(preview.canImport)
    }

    @Test
    fun badTagListsAreRefused() = runTest {
        val zip = zipOf(tagged())
        val cases = mapOf(
            "too many" to (1..21).joinToString("|") { "tag-$it" },
            "repeated" to "tag-trip|tag-trip",
            "transfer" to "tag-trip",
        )
        cases.forEach { (case, cell) ->
            val id = if (case == "transfer") "tx-transfer" else "tx-0"
            val edited = editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
                val row = rows.indexOfFirst { it[rows.first().indexOf("id")] == id }
                rows.setCell(row, "tag_ids", cell)
            }

            val preview = MemoryStore().prepare().invoke(edited)

            assertTrue(preview.hasIssues, case)
            assertFalse(preview.canImport, case)
        }
    }

    @Test
    fun aTagInAFileFromAnotherUserIsBroughtAlong() = runTest {
        val target = MemoryStore().also { it.switchUser("user-b") }

        val preview = target.prepare().invoke(zipOf(tagged()))
        target.apply().invoke(preview)

        assertEquals(listOf(TRIP.id, WORK.id), target.transactions.getValue("tx-0").value.tagIds)
        assertEquals(setOf(TRIP.id, WORK.id), target.tags.keys)
    }

    @Test
    fun aZipWithoutTheTagsFileIsRefused() = runTest {
        val files = readFiles(zipOf(tagged()))
        val without = writeZip(
            files.filterKeys { it != ExchangeFile.TAGS }.map { (file, rows) -> file.entryName to renderCsv(rows) },
        )

        val preview = MemoryStore().prepare().invoke(without)

        assertEquals(ImportIssueReason.MissingFile, preview.issues.single().reason)
    }

    @Test
    fun aStoredExpenseThatBecomesATransferLosesTheHiddenTag() = runTest {
        val source = tagged(TRIP.id)
        val later = STAMP + 1.days
        val transfer = source.transactions.getValue("tx-transfer").value.copy(id = "tx-0", updatedAt = later)
        source.transactions["tx-0"] = StoredRecord(transfer)
        val target = tagged(TRIP.id)
        target.setTags("tx-0", listOf(TRIP.id))
        target.transactions["tx-0"] = StoredRecord(target.transactions.getValue("tx-0").value, null)

        val preview = target.prepare().invoke(zipOf(source))
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.transactions.changed, preview.summary.toString())
        target.apply().invoke(preview)

        val written = target.transactions.getValue("tx-0").value
        assertEquals(TransactionType.TRANSFER, written.type)
        assertEquals(emptyList(), written.tagIds)
    }

    @Test
    fun aDeletedExpenseThatComesBackAsATransferLosesTheHiddenTag() = runTest {
        val source = tagged(TRIP.id)
        val later = STAMP + 1.days
        val transfer = source.transactions.getValue("tx-transfer").value.copy(id = "tx-0", updatedAt = later)
        source.transactions["tx-0"] = StoredRecord(transfer)
        val target = tagged(TRIP.id)
        target.setTags("tx-0", listOf(TRIP.id))
        target.transactions["tx-0"] = StoredRecord(target.transactions.getValue("tx-0").value, STAMP)

        val preview = target.prepare().invoke(zipOf(source))
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.transactions.restored, preview.summary.toString())
        target.apply().invoke(preview)

        val written = target.transactions.getValue("tx-0").value
        assertEquals(TransactionType.TRANSFER, written.type)
        assertEquals(emptyList(), written.tagIds)
    }
}
