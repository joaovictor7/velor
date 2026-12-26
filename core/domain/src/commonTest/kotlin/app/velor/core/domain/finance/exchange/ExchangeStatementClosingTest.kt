package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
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
    fun anInvestmentAccountWithAStatementIsImportedAndRoundTripsWithoutLoss() = runTest {
        val exported = usedDevice(closingDay = 25).exportData().bytes
        val zip = editedAccounts(exported) { rows ->
            rows.setCell(rows.accountRow(), "kind", AccountKind.INVESTMENT.name)
        }
        val device = MemoryStore().also { it.seedDefaults() }

        val preview = device.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        device.importZip(zip)
        val imported = device.accounts.getValue(account).value
        assertEquals(AccountKind.INVESTMENT, imported.kind)
        assertEquals(25, imported.statementClosingDay)
        assertNotNull(imported.settleInstallmentsFrom)

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(device.exportData().bytes)

        assertEquals(imported, target.accounts.getValue(account).value)
    }

    @Test
    fun aStatementWithoutAClosingDayRoundTrips() = runTest {
        val device = usedDevice().also { it.setClosingDay(null) }
        val start = device.accounts.getValue(account).value.settleInstallmentsFrom
        assertNotNull(start)

        val target = MemoryStore().also { it.seedDefaults() }
        target.importZip(device.exportData().bytes)

        assertNull(target.closingDay())
        assertEquals(start, target.accounts.getValue(account).value.settleInstallmentsFrom)
    }

    @Test
    fun anExportFailureNamesTheAccountInsteadOfOnlyItsRow() = runTest {
        val device = usedDevice(closingDay = 25)
        val record = device.accounts.getValue(account)
        device.accounts[account] = StoredRecord(record.value.copy(settleInstallmentsFrom = null), record.deletedAt)

        val result = assertIs<ExportResult.Failed>(device.export().invoke())

        assertEquals("Conta Corrente Açaí", result.issues.first { it.file == ExchangeFile.ACCOUNTS }.subject)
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
