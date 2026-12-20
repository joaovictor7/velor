package app.velor.core.domain.finance.exchange

import app.velor.core.testing.finance.ExchangeScenario
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExchangeUnreadRecordsTest {

    private suspend fun usedDevice() = MemoryStore().also {
        it.load(ExchangeScenario.usedDevice())
        it.completeMonthlyAt()
    }

    @Test
    fun `GIVEN rows that could not be read WHEN exporting THEN it is refused with the unread records reason`() = runTest {
        val store = usedDevice()
        store.unreadRecords = 2

        val result = store.export().invoke()

        val failed = assertIs<ExportResult.Failed>(result)
        assertEquals(listOf(ImportIssueReason.UnreadRecords), failed.issues.map { it.reason })
    }

    @Test
    fun `GIVEN rows that could not be read WHEN previewing a file THEN the preview has the issue and cannot be applied`() =
        runTest {
            val zip = usedDevice().exportData().bytes
            val target = MemoryStore().also { it.seedDefaults() }
            target.unreadRecords = 1

            val preview = target.prepare().invoke(zip)
            val result = target.apply().invoke(preview)

            assertTrue(preview.issues.any { it.reason == ImportIssueReason.UnreadRecords })
            assertIs<ImportResult.Rejected>(result)
            assertTrue(target.accounts.isEmpty() && target.transactions.isEmpty())
        }

    @Test
    fun `GIVEN a preview made while every row was readable WHEN a row cannot be read at apply THEN nothing is written`() =
        runTest {
            val zip = usedDevice().exportData().bytes
            val target = MemoryStore().also { it.seedDefaults() }
            val preview = target.prepare().invoke(zip)
            assertEquals(0, preview.issueTotal, preview.issues.toString())
            target.unreadRecords = 1

            val result = target.apply().invoke(preview)

            val rejected = assertIs<ImportResult.Rejected>(result)
            assertEquals(ImportIssueReason.UnreadRecords, rejected.issues.first().reason)
            assertTrue(target.accounts.isEmpty() && target.transactions.isEmpty())
        }

    @Test
    fun `GIVEN every row readable WHEN exporting THEN the export is not refused`() = runTest {
        assertIs<ExportResult.Ready>(usedDevice().export().invoke())
    }
}
