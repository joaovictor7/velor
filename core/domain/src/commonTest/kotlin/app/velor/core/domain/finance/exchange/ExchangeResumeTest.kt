package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Instant

class ExchangeResumeTest {

    private val convertedId = "tx-converted"

    private suspend fun source() = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
    }

    private suspend fun halfReceived(source: MemoryStore, missing: Set<String> = emptySet()) = MemoryStore().also {
        val whole = source.snapshot()
        it.load(
            FinanceSnapshot(
                whole.accounts, whole.categories, whole.series,
                whole.transactions.filterIndexed { index, row -> index % 2 == 0 && row.value.id !in missing },
            ),
        )
        it.completeMonthlyAt()
    }

    private fun MemoryStore.liveIds() = transactions.values.filter { it.deletedAt == null }.map { it.value.id }.toSet()

    @Test
    fun importingAgainOverHalfTheDataCompletesItWithoutDuplicates() = runTest {
        val source = source()
        val target = halfReceived(source)
        val zip = source.exportData().bytes

        val preview = target.prepare().invoke(zip)
        target.apply().invoke(preview)

        assertEquals(0, preview.issueTotal)
        assertEquals(source.liveIds(), target.liveIds())
        assertEquals(0, target.prepare().invoke(zip).summary.changed)
    }

    private val older = Instant.parse("2026-12-10T10:00:00Z")

    private suspend fun converted(): Pair<MemoryStore, FinancialTransaction> {
        val source = source()
        val row = source.transactions.values.first { it.deletedAt == null && it.value.occurrenceMonth != null }.value
        source.transactions.remove(row.id)
        source.transactions[convertedId] =
            StoredRecord(row.copy(id = convertedId, createdAt = STAMP, updatedAt = older))
        return source to row
    }

    private suspend fun MemoryStore.importFrom(source: MemoryStore): ImportPreview {
        val preview = prepare().invoke(source.exportData().bytes)
        apply().invoke(preview)
        return preview
    }

    private fun MemoryStore.editConverted() {
        val row = transactions.getValue(convertedId).value
        transactions[convertedId] =
            StoredRecord(row.copy(amountCents = row.amountCents * 2, updatedAt = CLOCK_NOW))
    }

    @Test
    fun aNewerVersionOfTheConvertedEntryIsImportedAfterTheSwap() = runTest {
        val (source, row) = converted()
        val target = halfReceived(source, missing = setOf(convertedId))
        target.importFrom(source)
        source.editConverted()

        val preview = target.importFrom(source)

        assertEquals(0, preview.issueTotal)
        assertEquals(1, preview.summary.transactions.updated)
        assertNotNull(target.transactions.getValue(row.id).deletedAt)
        assertEquals(source.liveIds(), target.liveIds())
    }

    @Test
    fun anUpdatedEntryAlsoTakesTheMonthOfALiveGeneratedOccurrence() = runTest {
        val (source, row) = converted()
        val target = halfReceived(source, missing = setOf(convertedId))
        target.transactions[convertedId] = source.transactions.getValue(convertedId)
        source.editConverted()

        val preview = target.importFrom(source)

        assertEquals(0, preview.issueTotal)
        assertNotNull(target.transactions.getValue(row.id).deletedAt)
        assertEquals(source.liveIds(), target.liveIds())
    }

    @Test
    fun aDeletedGeneratedOccurrenceDoesNotKeepItsMonth() = runTest {
        val (source, row) = converted()
        val target = halfReceived(source, missing = setOf(convertedId))
        target.delete(row.id)

        val preview = target.importFrom(source)

        assertEquals(0, preview.issueTotal)
        assertEquals(source.liveIds(), target.liveIds())
    }

    @Test
    fun aPaidOccurrenceKeepsItsMonthAndTheRestIsImported() = runTest {
        val (source, row) = converted()
        val target = halfReceived(source, missing = setOf(convertedId))
        val generated = target.transactions.getValue(row.id).value
        val paid = generated.copy(settled = true, createdAt = STAMP, updatedAt = older)
        target.transactions[row.id] = StoredRecord(paid)

        val preview = target.importFrom(source)

        assertEquals(0, preview.issueTotal)
        assertEquals(1, preview.summary.transactions.olderIgnored)
        assertEquals(paid, target.transactions.getValue(row.id).value)
        assertEquals(source.liveIds() - convertedId + row.id, target.liveIds())
    }

    @Test
    fun anOccurrenceSettledOnGenerationBeatsAnUneditedRowOfTheFile() = runTest {
        val (source, row) = converted()
        val unedited = source.transactions.getValue(convertedId).value.copy(updatedAt = STAMP)
        source.transactions[convertedId] = StoredRecord(unedited)
        val target = halfReceived(source, missing = setOf(convertedId))
        val paid = target.transactions.getValue(row.id).value.copy(settled = true, createdAt = STAMP, updatedAt = STAMP)
        target.transactions[row.id] = StoredRecord(paid)

        val preview = target.importFrom(source)

        assertEquals(0, preview.issueTotal)
        assertEquals(1, preview.summary.transactions.olderIgnored)
        assertEquals(paid, target.transactions.getValue(row.id).value)
        assertEquals(source.liveIds() - convertedId + row.id, target.liveIds())
    }

    @Test
    fun aConvertedEntryTakesBackItsMonthFromTheGeneratedOccurrence() = runTest {
        val source = source()
        val row = source.transactions.values.first { it.deletedAt == null && it.value.occurrenceMonth != null }.value
        source.transactions.remove(row.id)
        source.transactions[convertedId] = StoredRecord(row.copy(id = convertedId, updatedAt = CLOCK_NOW))
        val target = halfReceived(source, missing = setOf(convertedId))

        val preview = target.prepare().invoke(source.exportData().bytes)
        target.apply().invoke(preview)

        assertEquals(0, preview.issueTotal)
        assertNotNull(target.transactions.getValue(row.id).deletedAt)
        assertEquals(source.liveIds(), target.liveIds())
    }
}
