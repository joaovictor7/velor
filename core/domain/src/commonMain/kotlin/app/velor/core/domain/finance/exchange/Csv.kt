package app.velor.core.domain.finance.exchange

internal const val EXPORT_DELIMITER = ';'
private const val BOM = '\uFEFF'
private val formulaStarts = charArrayOf('=', '+', '-', '@', '\t', '\r')
private val delimiterCandidates = charArrayOf(';', ',', '\t')

internal class CsvFailure(val reason: ImportIssueReason, val row: Int? = null) : Exception(reason.name)

internal class CsvRecord(val number: Int, val cells: List<String>)

internal fun protectFormula(text: String): String {
    val rest = text.trimStart('\'')
    return if (rest.isNotEmpty() && rest[0] in formulaStarts) "'$text" else text
}

internal fun unprotectFormula(text: String): String {
    if (!text.startsWith('\'')) return text
    val rest = text.trimStart('\'')
    return if (rest.isNotEmpty() && rest[0] in formulaStarts) text.substring(1) else text
}

private val quotedChars = charArrayOf(';', ',', '\t', '"', '\r', '\n')

private fun needsQuotes(text: String) = text.any { it in quotedChars }

internal fun csvText(value: String?): String {
    if (value.isNullOrEmpty()) return ""
    val protected = protectFormula(value)
    return if (needsQuotes(protected)) "\"" + protected.replace("\"", "\"\"") + "\"" else protected
}

internal fun StringBuilder.appendCsvRow(cells: List<String>) {
    cells.forEachIndexed { index, cell ->
        if (index > 0) append(EXPORT_DELIMITER)
        append(cell)
    }
    append("\r\n")
}

internal fun String.withoutBom() = if (isNotEmpty() && this[0] == BOM) substring(1) else this

/** Reads RFC 4180 records; [limit] stops after that many non-blank records. Blank records still advance the number. */
internal fun parseCsv(text: String, delimiter: Char, limit: Int = Int.MAX_VALUE): List<CsvRecord> {
    val records = ArrayList<CsvRecord>()
    val cells = ArrayList<String>()
    val cell = StringBuilder()
    var number = 1
    var index = 0
    var quoted = false
    var wasQuoted = false
    var started = false
    var nonBlank = 0

    fun endCell() {
        cells += cell.toString()
        cell.setLength(0)
        wasQuoted = false
        started = false
    }

    fun endRecord(): Boolean {
        endCell()
        val blank = cells.all { it.isEmpty() }
        if (!blank) {
            records += CsvRecord(number, cells.toList())
            nonBlank++
        }
        cells.clear()
        number++
        return nonBlank >= limit
    }

    while (index < text.length) {
        val c = text[index]
        if (quoted) {
            if (c == '"') {
                if (index + 1 < text.length && text[index + 1] == '"') {
                    cell.append('"')
                    index++
                } else {
                    quoted = false
                }
            } else {
                cell.append(c)
            }
        } else when {
            c == '"' -> {
                if (started || wasQuoted) throw CsvFailure(ImportIssueReason.MalformedCsv, number)
                quoted = true
                wasQuoted = true
                started = true
            }
            c == delimiter -> endCell()
            c == '\n' || c == '\r' -> {
                if (c == '\r' && index + 1 < text.length && text[index + 1] == '\n') index++
                if (endRecord()) return records
            }
            wasQuoted -> throw CsvFailure(ImportIssueReason.MalformedCsv, number)
            else -> {
                started = true
                cell.append(c)
            }
        }
        index++
    }
    if (quoted) throw CsvFailure(ImportIssueReason.MalformedCsv, number)
    if (started || wasQuoted || cells.isNotEmpty() || cell.isNotEmpty()) endRecord()
    return records
}

internal fun normalizedHeader(cells: List<String>) = cells.map { it.trim().lowercase() }

internal sealed interface DelimiterChoice {
    class Found(val delimiter: Char) : DelimiterChoice
    class Failed(val reason: ImportIssueReason, val best: Char) : DelimiterChoice
}

/** The delimiter whose first record has every column of [file]; ambiguous when more than one has them. */
internal fun detectDelimiter(text: String, file: ExchangeFile): DelimiterChoice {
    var best = EXPORT_DELIMITER
    var bestScore = -1
    val viable = ArrayList<Char>()
    for (candidate in delimiterCandidates) {
        val header = try {
            parseCsv(text, candidate, limit = 1).firstOrNull()
        } catch (_: CsvFailure) {
            null
        } ?: continue
        val names = normalizedHeader(header.cells).toSet()
        val score = file.requiredColumns.count { it in names }
        if (score == file.requiredColumns.size) viable += candidate
        if (score > bestScore) {
            bestScore = score
            best = candidate
        }
    }
    return when {
        viable.size == 1 -> DelimiterChoice.Found(viable[0])
        viable.size > 1 -> DelimiterChoice.Failed(ImportIssueReason.DelimiterAmbiguous, best)
        else -> DelimiterChoice.Failed(ImportIssueReason.MissingColumn, best)
    }
}
