package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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
