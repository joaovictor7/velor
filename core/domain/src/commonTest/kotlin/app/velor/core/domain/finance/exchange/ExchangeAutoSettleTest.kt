package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExchangeAutoSettleTest {

    private suspend fun usedDevice(automatic: Boolean = true, parcelsOff: List<Int> = emptyList()) =
        MemoryStore().also { store ->
            store.load(ExchangeScenario.usedDevice())
            store.completeMonthlyAt()
            val tv = store.series.getValue("ser-tv")
            store.series["ser-tv"] = StoredRecord(tv.value.copy(autoSettle = automatic), tv.deletedAt)
            parcelsOff.forEach {
                val record = store.transactions.getValue("inst-$it")
                store.transactions["inst-$it"] =
                    StoredRecord(record.value.copy(autoSettle = false), record.deletedAt)
            }
        }

    private suspend fun importIntoNewDevice(zip: ByteArray) = MemoryStore().also {
        it.seedDefaults()
        it.apply().invoke(it.prepare().invoke(zip))
    }

    private fun MemoryStore.automatic() = series.getValue("ser-tv").value.autoSettle

    private suspend fun withoutColumn(store: MemoryStore) =
        editFile(store.exportData().bytes, ExchangeFile.SERIES) { rows -> rows.map { it.dropLast(1) } }

    @Test
    fun theChoiceIsWrittenLastAndRoundTrips() = runTest {
        val zip = usedDevice(automatic = false, parcelsOff = listOf(0, 1, 2)).exportData().bytes

        val rows = readFiles(zip).getValue(ExchangeFile.SERIES)
        assertEquals("auto_settle", rows.first().last())

        assertFalse(importIntoNewDevice(zip).automatic())
    }

    @Test
    fun aDeclaredAutomaticPurchaseStaysSoWithEveryInstallmentOffTheStatement() = runTest {
        val zip = usedDevice(parcelsOff = listOf(0, 1, 2)).exportData().bytes

        assertTrue(importIntoNewDevice(zip).automatic())
    }

    @Test
    fun aFileWithoutTheColumnIsAutomatic() = runTest {
        val zip = withoutColumn(usedDevice(automatic = false, parcelsOff = listOf(0, 1, 2)))

        assertTrue(importIntoNewDevice(zip).automatic())
    }

    @Test
    fun aRecurringSeriesPaidByHandIsRefused() = runTest {
        val exported = usedDevice().exportData().bytes
        val zip = editFile(exported, ExchangeFile.SERIES) { rows ->
            rows.setCell(rows.indexOfFirst { it[1] == "ser-rent" }, "auto_settle", "false")
        }

        val preview = MemoryStore().also { it.seedDefaults() }.prepare().invoke(zip)

        assertTrue(preview.issues.any { it.reason == ImportIssueReason.BrokenRule }, preview.issues.toString())
        assertFalse(preview.canImport)
    }
}
