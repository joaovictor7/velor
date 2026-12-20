package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExchangeStatementClosingTest {

    private val account = "acc-main"

    private suspend fun usedDevice(closingDay: Int? = null) = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
        if (closingDay != null) it.setClosingDay(closingDay)
    }

    private fun MemoryStore.setClosingDay(day: Int?) {
        val record = accounts.getValue(account)
        accounts[account] = StoredRecord(record.value.copy(statementClosingDay = day), record.deletedAt)
    }

    private fun MemoryStore.closingDay() = accounts.getValue(account).value.statementClosingDay

    private suspend fun MemoryStore.importZip(zip: ByteArray) = apply().invoke(prepare().invoke(zip))

    private fun List<List<String>>.accountRow() = indexOfFirst { it[1] == account }

    private fun editedAccounts(zip: ByteArray, transform: (List<List<String>>) -> List<List<String>>) =
        editFile(zip, ExchangeFile.ACCOUNTS, transform)

    @Test
    fun theClosingDayIsWrittenLastAndRoundTrips() = runTest {
        val zip = usedDevice(closingDay = 25).exportData().bytes

        val rows = readFiles(zip).getValue(ExchangeFile.ACCOUNTS)
        assertEquals("statement_closing_day", rows.first().last())
        assertEquals("25", rows.cell(rows.accountRow(), "statement_closing_day"))

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(zip)

        assertEquals(25, target.closingDay())
    }

    @Test
    fun anOlderBackupWithoutTheColumnKeepsTheStoredDay() = runTest {
        val zip = editFile(usedDevice().exportData().bytes, ExchangeFile.ACCOUNTS) { rows ->
            rows.map { it.dropLast(1) }
        }
        val device = usedDevice(closingDay = 25)

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.accounts.updated)
        device.importZip(zip)

        assertEquals(25, device.closingDay())
    }

    @Test
    fun anEmptyCellKeepsTheStoredDay() = runTest {
        val exported = usedDevice().exportData().bytes
        val zip = editedAccounts(exported) { rows -> rows.setCell(rows.accountRow(), "statement_closing_day", "") }
        val device = usedDevice(closingDay = 25)

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.accounts.updated)
        device.importZip(zip)

        assertEquals(25, device.closingDay())
    }

    @Test
    fun anEmptyCellOnADeviceWithoutADayStaysWithoutOne() = runTest {
        val zip = usedDevice().exportData().bytes
        val device = usedDevice()

        device.importZip(zip)

        assertNull(device.closingDay())
    }

    @Test
    fun aDayOutsideOneToThirtyOneIsRefusedWithTheReasonAndNothingIsWritten() = runTest {
        val exported = usedDevice(closingDay = 25).exportData().bytes
        listOf("0", "32", "-1", "abc", "2.5").forEach { value ->
            val zip = editedAccounts(exported) { rows ->
                rows.setCell(rows.accountRow(), "statement_closing_day", value)
            }
            val device = usedDevice(closingDay = 10)

            val preview = device.prepare().invoke(zip)

            assertTrue(
                preview.issues.any {
                    it.column == "statement_closing_day" && it.reason == ImportIssueReason.InvalidClosingDay
                },
                "$value: ${preview.issues}",
            )
            assertEquals(false, preview.canImport)
            assertEquals(10, device.closingDay())
        }
    }

    @Test
    fun theLimitDaysOneAndThirtyOneAreAccepted() = runTest {
        val exported = usedDevice(closingDay = 25).exportData().bytes
        listOf(1, 31).forEach { day ->
            val zip = editedAccounts(exported) { rows ->
                rows.setCell(rows.accountRow(), "statement_closing_day", day.toString())
                    .setCell(rows.accountRow(), "updated_at", "2026-12-18T10:00:00.000Z")
            }
            val device = usedDevice(closingDay = 10)

            val preview = device.prepare().invoke(zip)
            assertEquals(0, preview.issueTotal, preview.issues.toString())
            device.importZip(zip)

            assertEquals(day, device.closingDay())
        }
    }
}
