package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExchangeNextStatementTest {

    private suspend fun usedDevice(marked: Boolean = false) = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
        if (marked) it.mark("inst-1")
    }

    private fun MemoryStore.mark(id: String) {
        val record = transactions.getValue(id)
        transactions[id] = StoredRecord(record.value.copy(onNextStatement = true), record.deletedAt)
    }

    private fun MemoryStore.isMarked(id: String) = transactions.getValue(id).value.onNextStatement

    private suspend fun MemoryStore.importZip(zip: ByteArray) = apply().invoke(prepare().invoke(zip))

    private fun List<List<String>>.rowOf(id: String) = indexOfFirst { it[1] == id }

    private fun editedTransactions(zip: ByteArray, transform: (List<List<String>>) -> List<List<String>>) =
        editFile(zip, ExchangeFile.TRANSACTIONS, transform)

    @Test
    fun theMarkIsWrittenLastForInstallmentsOnlyAndRoundTrips() = runTest {
        val zip = usedDevice(marked = true).exportData().bytes

        val rows = readFiles(zip).getValue(ExchangeFile.TRANSACTIONS)
        assertEquals("on_next_statement", rows.first().last())
        assertEquals("true", rows.cell(rows.rowOf("inst-1"), "on_next_statement"))
        assertEquals("false", rows.cell(rows.rowOf("inst-0"), "on_next_statement"))
        assertEquals("", rows.cell(rows.rowOf("tx-ancient"), "on_next_statement"))

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(zip)

        assertTrue(target.isMarked("inst-1"))
        assertEquals(false, target.isMarked("inst-0"))
    }

    @Test
    fun anOlderBackupWithoutTheColumnKeepsTheStoredMark() = runTest {
        val zip = editedTransactions(usedDevice().exportData().bytes) { rows -> rows.map { it.dropLast(1) } }
        val device = usedDevice(marked = true)

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.transactions.updated)
        device.importZip(zip)

        assertTrue(device.isMarked("inst-1"))
    }

    @Test
    fun anEmptyCellKeepsTheStoredMark() = runTest {
        val exported = usedDevice().exportData().bytes
        val zip = editedTransactions(exported) { rows -> rows.setCell(rows.rowOf("inst-1"), "on_next_statement", "") }
        val device = usedDevice(marked = true)

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.transactions.updated)
        device.importZip(zip)

        assertTrue(device.isMarked("inst-1"))
    }

    @Test
    fun anInvalidValueIsRefusedWithTheReasonAndNothingIsWritten() = runTest {
        val exported = usedDevice().exportData().bytes
        listOf("maybe", "2", "tru").forEach { value ->
            val zip = editedTransactions(exported) { rows ->
                rows.setCell(rows.rowOf("inst-1"), "on_next_statement", value)
            }
            val device = usedDevice()

            val preview = device.prepare().invoke(zip)

            assertTrue(
                preview.issues.any {
                    it.column == "on_next_statement" && it.reason == ImportIssueReason.InvalidBoolean
                },
                "$value: ${preview.issues}",
            )
            assertEquals(false, preview.canImport)
            assertEquals(false, device.isMarked("inst-1"))
        }
    }

    @Test
    fun theMarkOnAnEntryThatIsNotAnInstallmentIsRefusedWithTheReason() = runTest {
        val exported = usedDevice().exportData().bytes
        val zip = editedTransactions(exported) { rows ->
            rows.setCell(rows.rowOf("tx-ancient"), "on_next_statement", "true")
        }
        val device = usedDevice()

        val preview = device.prepare().invoke(zip)

        assertTrue(
            preview.issues.any {
                it.column == "on_next_statement" && it.reason == ImportIssueReason.UnexpectedNextStatement
            },
            preview.issues.toString(),
        )
        assertEquals(false, preview.canImport)
    }
}
