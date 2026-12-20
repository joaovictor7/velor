package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ExchangeGeneratedOccurrenceTest {

    private val early = Instant.parse("2026-12-02T10:00:00Z")
    private val edited = Instant.parse("2026-12-03T10:00:00Z")
    private val late = Instant.parse("2026-12-10T10:00:00Z")

    private suspend fun usedDevice() = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
    }

    private fun MemoryStore.occurrenceId() =
        transactions.values.first { it.value.occurrenceMonth != null && it.deletedAt == null }.value.id

    private fun MemoryStore.amountOf(id: String) = transactions.getValue(id).value.amountCents

    private fun MemoryStore.stamp(
        id: String,
        created: Instant,
        updated: Instant,
        amountFactor: Long = 1,
        deletedAt: Instant? = null,
    ) {
        val row = transactions.getValue(id).value
        transactions[id] = StoredRecord(
            row.copy(amountCents = row.amountCents * amountFactor, createdAt = created, updatedAt = updated),
            deletedAt,
        )
    }

    private suspend fun importFrom(source: MemoryStore, target: MemoryStore): ImportPreview {
        val preview = target.prepare().invoke(source.exportData().bytes)
        target.apply().invoke(preview)
        return preview
    }

    @Test
    fun anEditedOccurrenceInTheFileBeatsANewerGeneratedOne() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        val original = device.amountOf(id)
        source.stamp(id, created = early, updated = edited, amountFactor = 2)
        device.stamp(id, created = late, updated = late)

        val preview = importFrom(source, device)

        assertEquals(original * 2, device.amountOf(id))
        assertEquals(1, preview.summary.transactions.updated)
        assertEquals(0, preview.summary.transactions.olderIgnored)
    }

    @Test
    fun aGeneratedOccurrenceInTheFileNeverBeatsAnEditedStoredOne() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        val original = device.amountOf(id)
        source.stamp(id, created = late, updated = late, amountFactor = 3)
        device.stamp(id, created = early, updated = edited, amountFactor = 2)

        val preview = importFrom(source, device)

        assertEquals(original * 2, device.amountOf(id))
        assertEquals(1, preview.summary.transactions.olderIgnored)
        assertEquals(0, preview.summary.transactions.updated)
    }

    @Test
    fun whenNeitherSideWasEditedTheLaterOneStillWins() = runTest {
        val source = usedDevice()
        val older = usedDevice()
        val id = source.occurrenceId()
        val original = older.amountOf(id)
        source.stamp(id, created = late, updated = late, amountFactor = 2)
        older.stamp(id, created = early, updated = early)

        importFrom(source, older)
        assertEquals(original * 2, older.amountOf(id))

        val newer = usedDevice()
        newer.stamp(id, created = late, updated = late)
        source.stamp(id, created = early, updated = early, amountFactor = 1)
        val preview = importFrom(source, newer)
        assertEquals(original, newer.amountOf(id))
        assertEquals(1, preview.summary.transactions.olderIgnored)
    }

    @Test
    fun anEditedOccurrenceInTheFileBringsBackADeletedGeneratedOne() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        val original = device.amountOf(id)
        source.stamp(id, created = early, updated = edited, amountFactor = 2)
        device.stamp(id, created = late, updated = late, deletedAt = late)

        val preview = importFrom(source, device)

        assertNull(device.transactions.getValue(id).deletedAt)
        assertEquals(original * 2, device.amountOf(id))
        assertEquals(1, preview.summary.transactions.restored)
    }

    @Test
    fun aDeletionInTheFileReachesAGeneratedOccurrenceNeverEdited() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        device.stamp(id, created = early, updated = early)
        source.delete(id)

        val preview = importFrom(source, device)

        assertNotNull(device.transactions.getValue(id).deletedAt)
        assertEquals(1, preview.summary.deletedOccurrences)
    }

    @Test
    fun aDeletionInTheFileLeavesAnEditedOccurrenceAlive() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        device.stamp(id, created = early, updated = edited, amountFactor = 2)
        source.delete(id)

        val preview = importFrom(source, device)

        assertNull(device.transactions.getValue(id).deletedAt)
        assertEquals(0, preview.summary.deletedOccurrences)
    }

    @Test
    fun anEditedOccurrenceTakenFromTheFileIsStampedWithoutUpdatingBeforeCreating() = runTest {
        val source = usedDevice()
        val device = usedDevice()
        val id = source.occurrenceId()
        source.stamp(id, created = early, updated = edited, amountFactor = 2)
        device.stamp(id, created = late, updated = late)

        importFrom(source, device)

        val row = device.transactions.getValue(id).value
        assertTrue(row.createdAt <= row.updatedAt)
        assertEquals(early, row.createdAt)
        assertEquals(edited, row.updatedAt)
        assertEquals(0, importFrom(source, device).summary.transactions.updated)
    }
}
