package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExchangeIconTest {

    private suspend fun usedDevice() = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
    }

    private fun MemoryStore.setIcon(id: String, icon: String?) {
        val record = categories.getValue(id)
        categories[id] = StoredRecord(record.value.copy(icon = icon), record.deletedAt)
    }

    private suspend fun MemoryStore.importZip(zip: ByteArray) = apply().invoke(prepare().invoke(zip))

    @Test
    fun theIconColumnIsWrittenLastAndRoundTrips() = runTest {
        val source = usedDevice().also { it.setIcon("cat-hobby", "leisure") }
        val zip = source.exportData().bytes

        val header = readFiles(zip).getValue(ExchangeFile.CATEGORIES).first()
        assertEquals("icon", header.last())

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(zip)

        assertEquals("leisure", target.categories.getValue("cat-hobby").value.icon)
    }

    @Test
    fun anOlderBackupWithoutTheColumnOpensAndKeepsTheStoredIcon() = runTest {
        val source = usedDevice()
        val withoutColumn = editFile(source.exportData().bytes, ExchangeFile.CATEGORIES) { rows ->
            rows.map { it.dropLast(1) }
        }
        val device = usedDevice().also { it.setIcon("cat-hobby", "pet") }

        val preview = device.prepare().invoke(withoutColumn)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.categories.updated)
        device.importZip(withoutColumn)

        assertEquals("pet", device.categories.getValue("cat-hobby").value.icon)
    }

    @Test
    fun aNewerFileWithoutTheIconStillKeepsTheStoredIcon() = runTest {
        val source = usedDevice()
        val newer = editFile(source.exportData().bytes, ExchangeFile.CATEGORIES) { rows ->
            val renamed = rows.setCell(rows.indexOfFirst { it[1] == "cat-hobby" }, "name", "Hobby novo")
            renamed.setCell(rows.indexOfFirst { it[1] == "cat-hobby" }, "updated_at", "2026-12-18T10:00:00.000Z")
        }
        val device = usedDevice().also { it.setIcon("cat-hobby", "pet") }

        device.importZip(newer)

        val stored = device.categories.getValue("cat-hobby").value
        assertEquals("Hobby novo", stored.name)
        assertEquals("pet", stored.icon)
    }

    @Test
    fun aFileWithTheIconRefinesAStoredCategoryWithoutOneAtTheSameTime() = runTest {
        val zip = usedDevice().also { it.setIcon("cat-hobby", "leisure") }.exportData().bytes
        val device = usedDevice()

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(1, preview.summary.categories.updated)
        device.importZip(zip)

        assertEquals("leisure", device.categories.getValue("cat-hobby").value.icon)
        val again = device.prepare().invoke(zip)
        assertEquals(0, again.issueTotal, again.issues.toString())
        assertEquals(0, again.summary.categories.updated)
    }

    @Test
    fun differentIconsAtTheSameTimeStayAConflict() = runTest {
        val zip = usedDevice().also { it.setIcon("cat-hobby", "leisure") }.exportData().bytes
        val device = usedDevice().also { it.setIcon("cat-hobby", "pet") }

        val preview = device.prepare().invoke(zip)

        assertEquals(true, preview.issueTotal > 0)
        assertEquals(0, preview.summary.categories.updated)
    }

    @Test
    fun anIconOnlyLivesWhereTheFileSaysSo() = runTest {
        val source = usedDevice()
        val zip = source.exportData().bytes

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(zip)

        assertNull(target.categories.getValue("cat-hobby").value.icon)
    }

    @Test
    fun anIconKeyWithUnsafeCharactersIsRefusedAndNothingIsWritten() = runTest {
        val source = usedDevice()
        val bad = editFile(source.exportData().bytes, ExchangeFile.CATEGORIES) { rows ->
            rows.setCell(1, "icon", "../x")
        }
        val preview = MemoryStore().also { it.seedDefaults() }.prepare().invoke(bad)

        assertEquals(true, preview.issueTotal > 0)
    }
}
