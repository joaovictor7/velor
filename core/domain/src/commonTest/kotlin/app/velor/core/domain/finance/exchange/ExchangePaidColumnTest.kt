package app.velor.core.domain.finance.exchange

import app.velor.core.testing.BaseTest
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The paid mark of the transactions file: `settled` since format 2, `settled_on` in format 1. */
class ExchangePaidColumnTest : BaseTest() {

    private val source = MemoryStore().also { it.load(sampleSnapshot()) }

    private suspend fun exported() = source.exportData().bytes

    /** Rewrites an export as the format 1 did: a payment date instead of the paid mark. */
    private fun formatOne(zip: ByteArray, delimiter: Char = ';', paymentDate: (String) -> String = { "2025-01-09" }) =
        rebuild(zip) { file, rows ->
            val paid = if (file == ExchangeFile.TRANSACTIONS) rows.first().indexOf("settled") else -1
            val edited = rows.mapIndexed { r, cells ->
                cells.mapIndexed { c, cell ->
                    when {
                        r == 0 && c == paid -> "settled_on"
                        r == 0 -> cell
                        c == 0 -> "1"
                        c == paid -> if (cell == "true") paymentDate(cell) else ""
                        else -> cell
                    }
                }
            }
            renderCsv(edited, delimiter = delimiter)
        }

    private fun withColumn(zip: ByteArray, column: String, value: (String) -> String) =
        editFile(zip, ExchangeFile.TRANSACTIONS) { rows ->
            val paid = rows.first().indexOf("settled")
            rows.mapIndexed { r, cells -> cells + if (r == 0) column else value(cells[paid]) }
        }

    private fun paidById(store: MemoryStore) = store.transactions.values.associate { it.value.id to it.value.settled }

    private suspend fun imported(zip: ByteArray): MemoryStore {
        val target = MemoryStore()
        val preview = target.prepare().invoke(zip)
        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertIs<ImportResult.Imported>(target.apply().invoke(preview))
        return target
    }

    @Test
    fun `GIVEN an export WHEN reading its columns THEN the version is 2 with the paid mark and no payment date`() =
        runTest {
            val rows = readFiles(exported()).getValue(ExchangeFile.TRANSACTIONS)

            assertContains(rows.first(), "settled")
            assertFalse("settled_on" in rows.first())
            assertTrue(rows.drop(1).all { it[0] == "2" })
            val column = rows.first().indexOf("settled")
            assertEquals(setOf("true", "false"), rows.drop(1).map { it[column] }.toSet())
        }

    @Test
    fun `GIVEN a format 1 file WHEN importing THEN a payment date means paid and an empty one means pending`() =
        runTest {
            val target = imported(formatOne(exported()))

            assertEquals(paidById(source), paidById(target))
            assertSameLive(sampleSnapshot(), target.snapshot())
        }

    @Test
    fun `GIVEN a format 1 file with each delimiter WHEN importing THEN it is read the same way`() = runTest {
        val zip = exported()

        listOf(';', ',', '\t').forEach { delimiter ->
            val target = imported(formatOne(zip, delimiter))

            assertEquals(paidById(source), paidById(target), "delimiter '$delimiter'")
        }
    }

    @Test
    fun `GIVEN a format 1 file with a broken payment date WHEN importing THEN nothing is written`() = runTest {
        val target = MemoryStore()

        val preview = target.prepare().invoke(formatOne(exported()) { "31/02/2026" })

        assertFalse(preview.canImport)
        assertTrue(preview.issues.isNotEmpty())
        assertTrue(preview.issues.all { it.column == "settled_on" && it.reason == ImportIssueReason.InvalidDate })
        assertIs<ImportResult.Rejected>(target.apply().invoke(preview))
        assertTrue(target.transactions.isEmpty())
    }

    @Test
    fun `GIVEN a format 1 file over the same data already converted WHEN importing THEN nothing changes`() = runTest {
        val target = MemoryStore().also { it.load(sampleSnapshot()) }

        val preview = target.prepare().invoke(formatOne(exported()))

        assertEquals(0, preview.issueTotal, preview.issues.toString())
        assertEquals(0, preview.summary.changed, preview.summary.toString())
        assertEquals(0, preview.summary.transactions.created)
    }

    @Test
    fun `GIVEN both columns WHEN importing THEN the paid mark wins over the payment date`() = runTest {
        val opposite = withColumn(exported(), "settled_on") { if (it == "true") "" else "2026-06-01" }

        val target = imported(opposite)

        assertEquals(paidById(source), paidById(target))
    }

    @Test
    fun `GIVEN neither column WHEN importing THEN the paid mark is reported as missing`() = runTest {
        val zip = editFile(exported(), ExchangeFile.TRANSACTIONS) { rows ->
            val paid = rows.first().indexOf("settled")
            rows.map { cells -> cells.filterIndexed { c, _ -> c != paid } }
        }

        val preview = MemoryStore().prepare().invoke(zip)

        assertFalse(preview.canImport)
        val issue = preview.issues.single()
        assertEquals(ImportIssueReason.MissingColumn, issue.reason)
        assertEquals("settled", issue.column)
    }

    @Test
    fun `GIVEN an empty paid mark WHEN importing THEN the value is missing even with a payment date`() = runTest {
        val blank = editFile(exported(), ExchangeFile.TRANSACTIONS) { it.setCell(1, "settled", "") }
        val zip = editFile(blank, ExchangeFile.TRANSACTIONS) { rows ->
            rows.mapIndexed { r, cells -> cells + if (r == 0) "settled_on" else "2026-06-01" }
        }

        listOf(blank, zip).forEach { file ->
            val preview = MemoryStore().prepare().invoke(file)

            assertFalse(preview.canImport)
            val issue = preview.issues.single()
            assertEquals(ImportIssueReason.MissingValue, issue.reason)
            assertEquals("settled", issue.column)
        }
    }
}
