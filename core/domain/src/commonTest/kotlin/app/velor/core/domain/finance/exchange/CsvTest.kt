package app.velor.core.domain.finance.exchange

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class CsvTest {

    private val samples = listOf(
        "=1+1", "+x", "-x", "@sum", "\t=x", "'=x", "''=x", "'abc", "'", "plain", "=", "a=b", "x'=y",
        "a;b", "a,b", "aspas \"duplas\"", "linha 1\nlinha 2", "cr\r\nlf", "Café ção 日本語 😀",
    )

    @Test
    fun formulaGuardIsReversibleForAnyText() {
        samples.forEach { assertEquals(it, unprotectFormula(protectFormula(it)), "sample: ${it.length}") }
    }

    @Test
    fun textThatCouldBeAFormulaIsExportedWithAGuard() {
        listOf("=1+1", "+1", "-1", "@a", "'=x").forEach { assertEquals('\'', protectFormula(it)[0]) }
        listOf("plain", "a=b", "'abc", "").forEach { assertEquals(it, protectFormula(it)) }
    }

    @Test
    fun rowsRoundTripThroughQuotingAndParsing() {
        val builder = StringBuilder().append('\uFEFF')
        builder.appendCsvRow(listOf("a", "b"))
        samples.filter { it.isNotEmpty() }.forEach { builder.appendCsvRow(listOf(csvText(it), "-12345")) }
        val records = parseCsv(builder.toString().withoutBom(), ';')
        assertEquals(samples.size + 1, records.size)
        samples.forEachIndexed { index, sample ->
            assertEquals(sample, unprotectFormula(records[index + 1].cells[0]))
            assertEquals("-12345", records[index + 1].cells[1])
        }
    }

    @Test
    fun anyLineEndingIsAcceptedAndBlankRowsKeepTheRowNumber() {
        val records = parseCsv("a;b\r\n1;2\n\n3;4\r5;6", ';')
        assertEquals(listOf(1, 2, 4, 5), records.map { it.number })
        assertEquals(listOf("5", "6"), records.last().cells)
    }

    @Test
    fun malformedQuotingIsAnError() {
        listOf("a;\"b", "a;\"b\"c;d", "a;b\"c").forEach { text ->
            val failure = assertFailsWith<CsvFailure> { parseCsv(text, ';') }
            assertEquals(ImportIssueReason.MalformedCsv, failure.reason)
        }
    }

    @Test
    fun delimiterIsDetectedFromTheHeaderOnly() {
        val header = ExchangeFile.CATEGORIES.columns
        listOf(';', ',', '\t').forEach { delimiter ->
            val text = header.joinToString(delimiter.toString()) + "\r\n"
            val found = assertIs<DelimiterChoice.Found>(detectDelimiter(text, ExchangeFile.CATEGORIES))
            assertEquals(delimiter, found.delimiter)
        }
        val missing = detectDelimiter("format;id;name\r\n", ExchangeFile.CATEGORIES)
        assertEquals(ImportIssueReason.MissingColumn, assertIs<DelimiterChoice.Failed>(missing).reason)
    }

    @Test
    fun hostileInputDoesNotBlowUp() {
        val deep = "\"" + "\"\"".repeat(100_000) + "\""
        assertEquals(1, parseCsv(deep, ';').size)
        assertEquals(0, parseCsv(";".repeat(50_000), ';').size)
    }
}
