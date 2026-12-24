package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.isValidIconKey
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.math.abs
import kotlin.time.Instant

internal class Parsed<out T>(val row: Int, val value: T)

internal class ParsedImport(
    val accounts: List<Parsed<FinancialAccount>>,
    val categories: List<Parsed<Category>>,
    val series: List<Parsed<TransactionSeries>>,
    val transactions: List<Parsed<FinancialTransaction>>,
    val tombstones: List<Parsed<Tombstone>>,
    val invalidIds: Map<ExchangeFile, Set<String>>,
    val undeclaredNextStatement: Set<Int> = emptySet(),
) {
    override fun toString() =
        "ParsedImport(accounts=${accounts.size}, categories=${categories.size}, series=${series.size}, " +
            "transactions=${transactions.size}, tombstones=${tombstones.size})"
}

private sealed interface TransactionRow {
    class Live(
        val value: FinancialTransaction,
        val nextStatementDeclared: Boolean = true,
    ) : TransactionRow

    class Dead(val value: Tombstone) : TransactionRow
}

internal class IssueLog {
    val items = ArrayList<ImportIssue>()
    var total = 0
        private set

    fun add(issue: ImportIssue) {
        total++
        if (items.size < FinanceExchange.MAX_REPORTED_ISSUES) items += issue
    }
}

internal class ParseResult(val parsed: ParsedImport?, val ignoredEntries: Int, val ignoredColumns: Int)

private val earliestInstant = Instant.parse("${FinanceExchange.MIN_YEAR}-01-01T00:00:00Z")

internal fun parseImport(bytes: ByteArray, now: Instant, log: IssueLog): ParseResult {
    if (bytes.size > FinanceExchange.MAX_ARCHIVE_BYTES) {
        val limit = FinanceExchange.MAX_ARCHIVE_BYTES.toLong()
        log.add(ImportIssue(null, null, null, ImportIssueReason.ArchiveTooLarge, number = limit))
        return ParseResult(null, 0, 0)
    }
    val zip = try {
        readExchangeZip(bytes)
    } catch (failure: ZipFailure) {
        log.add(ImportIssue(null, null, null, failure.reason))
        return ParseResult(null, 0, 0)
    }
    val missing = ExchangeFile.entries.filter { it !in zip.files }
    missing.forEach { log.add(ImportIssue(it, null, null, ImportIssueReason.MissingFile)) }
    if (missing.isNotEmpty()) return ParseResult(null, zip.ignoredEntries, 0)

    val invalid = HashMap<ExchangeFile, MutableSet<String>>()
    var ignoredColumns = 0
    var fileFailed = false
    fun <T> read(file: ExchangeFile, map: (Cells) -> T?): List<Parsed<T>> {
        val table = readTable(file, zip.files.getValue(file), log)
        if (table == null) {
            fileFailed = true
            return emptyList()
        }
        ignoredColumns += table.ignoredColumns
        val ids = HashSet<String>()
        val bad = invalid.getOrPut(file) { HashSet() }
        val rows = ArrayList<Parsed<T>>(table.rows.size)
        for (record in table.rows) {
            if (record.cells.size != table.width) {
                log.add(ImportIssue(file, record.number, null, ImportIssueReason.WrongCellCount))
                continue
            }
            val cells = Cells(file, record.number, table.index, record.cells, log, now)
            if (!cells.checkFormat()) {
                if (cells.futureVersion) {
                    fileFailed = true
                    break
                }
                continue
            }
            val value = map(cells)
            val id = cells.idOrNull()
            if (value == null || !cells.ok) {
                if (id != null) bad += id
                continue
            }
            if (id == null || !ids.add(id)) {
                cells.fail("id", ImportIssueReason.DuplicateId)
                id?.let { bad += it }
                continue
            }
            rows += Parsed(record.number, value)
        }
        return rows
    }

    val accounts = read(ExchangeFile.ACCOUNTS, ::accountOf)
    val categories = read(ExchangeFile.CATEGORIES, ::categoryOf)
    val series = read(ExchangeFile.SERIES, ::seriesOf)
    val rows = read(ExchangeFile.TRANSACTIONS, ::transactionOf)
    val transactions = rows.mapNotNull { row -> (row.value as? TransactionRow.Live)?.let { Parsed(row.row, it.value) } }
    val tombstones = rows.mapNotNull { row -> (row.value as? TransactionRow.Dead)?.let { Parsed(row.row, it.value) } }
    val undeclared = rows.filter { (it.value as? TransactionRow.Live)?.nextStatementDeclared == false }
        .map { it.row }.toSet()
    if (fileFailed) return ParseResult(null, zip.ignoredEntries, ignoredColumns)
    val systemKeys = HashSet<String>()
    val clean = categories.filter { parsed ->
        val key = parsed.value.systemKey
        (key == null || systemKeys.add(key)).also {
            if (!it) {
                log.add(
                    ImportIssue(
                        ExchangeFile.CATEGORIES, parsed.row, "system_key", ImportIssueReason.DuplicateSystemKey,
                    ),
                )
            }
        }
    }
    return ParseResult(
        ParsedImport(accounts, clean, series, transactions, tombstones, invalid, undeclared),
        zip.ignoredEntries,
        ignoredColumns,
    )
}

private class Table(val index: Map<String, Int>, val width: Int, val rows: List<CsvRecord>, val ignoredColumns: Int)

private fun readTable(file: ExchangeFile, bytes: ByteArray, log: IssueLog): Table? {
    val text = try {
        bytes.decodeToString(throwOnInvalidSequence = true).withoutBom()
    } catch (_: Exception) {
        log.add(ImportIssue(file, null, null, ImportIssueReason.NotUtf8))
        return null
    }
    if (text.contains('\u0000')) {
        log.add(ImportIssue(file, null, null, ImportIssueReason.NotUtf8))
        return null
    }
    if (text.isBlank()) {
        log.add(ImportIssue(file, null, null, ImportIssueReason.EmptyFile))
        return null
    }
    val delimiter = when (val choice = detectDelimiter(text, file)) {
        is DelimiterChoice.Found -> choice.delimiter
        is DelimiterChoice.Failed -> {
            if (choice.reason == ImportIssueReason.DelimiterAmbiguous) {
                log.add(ImportIssue(file, 1, null, choice.reason))
            } else {
                val names = try {
                    parseCsv(text, choice.best, limit = 1).firstOrNull()?.let { normalizedHeader(it.cells) }.orEmpty()
                } catch (_: CsvFailure) {
                    emptyList()
                }
                file.missingColumns(names).forEach {
                    log.add(ImportIssue(file, 1, it, ImportIssueReason.MissingColumn))
                }
            }
            return null
        }
    }
    val records = try {
        parseCsv(text, delimiter, limit = file.maxRows + 2)
    } catch (failure: CsvFailure) {
        log.add(ImportIssue(file, failure.row, null, failure.reason))
        return null
    }
    if (records.size > file.maxRows + 1) {
        log.add(ImportIssue(file, null, null, ImportIssueReason.TooManyRows, number = file.maxRows.toLong()))
        return null
    }
    val names = normalizedHeader(records[0].cells)
    val missing = file.missingColumns(names)
    if (missing.isNotEmpty()) {
        missing.forEach { log.add(ImportIssue(file, 1, it, ImportIssueReason.MissingColumn)) }
        return null
    }
    val index = HashMap<String, Int>()
    var duplicated = false
    names.forEachIndexed { position, name ->
        if (name in file.readableColumns) {
            if (name in index) {
                duplicated = true
                log.add(ImportIssue(file, 1, name, ImportIssueReason.DuplicateColumn))
            }
            index[name] = position
        }
    }
    if (duplicated) return null
    val ignored = names.count { it.isNotEmpty() && it !in file.readableColumns }
    return Table(index, names.size, records.drop(1), ignored)
}

private class Cells(
    val file: ExchangeFile,
    val row: Int,
    private val index: Map<String, Int>,
    private val cells: List<String>,
    private val log: IssueLog,
    private val now: Instant,
) {
    var ok = true
        private set
    var futureVersion = false
        private set

    fun fail(column: String?, reason: ImportIssueReason, rule: FinanceError? = null, number: Long? = null) {
        ok = false
        log.add(ImportIssue(file, row, column, reason, rule, number))
    }

    private fun raw(column: String) = cells[index.getValue(column)]

    fun checkFormat(): Boolean {
        val value = raw("format").trim()
        val number = value.toLongOrNull()
        when {
            value.isEmpty() -> fail("format", ImportIssueReason.MissingFormat)
            number == null || number < 1 -> fail("format", ImportIssueReason.InvalidFormat)
            number > FinanceExchange.FORMAT_VERSION -> {
                futureVersion = true
                fail("format", ImportIssueReason.UnsupportedFormatVersion, number = number)
            }
            else -> return true
        }
        return false
    }

    fun idOrNull(): String? {
        val value = unprotectFormula(raw("id")).trim().lowercase()
        return value.takeIf { isValidId(it) }
    }

    fun text(column: String, required: Boolean = true, multiline: Boolean = false): String? {
        val value = unprotectFormula(raw(column)).cleanedForExchange(multiline)
        if (value.isBlank()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        if (value.length > FinanceExchange.MAX_FIELD_LENGTH) {
            fail(column, ImportIssueReason.InvalidText)
            return null
        }
        return value
    }

    fun closingDay(column: String): Int? {
        if (column !in index) return null
        val value = raw(column).trim()
        if (value.isEmpty()) return null
        val day = value.toIntOrNull()
        if (day == null || day !in 1..FinanceLimits.MAX_DAY_OF_MONTH) fail(column, ImportIssueReason.InvalidClosingDay)
        return day
    }

    fun iconKey(column: String): String? {
        if (column !in index) return null
        val value = unprotectFormula(raw(column)).trim()
        if (value.isEmpty()) return null
        if (!value.isValidIconKey()) fail(column, ImportIssueReason.InvalidText)
        return value
    }

    fun id(column: String, required: Boolean = true): String? {
        val value = unprotectFormula(raw(column)).trim().lowercase()
        if (value.isEmpty()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        if (!isValidId(value)) fail(column, ImportIssueReason.InvalidId)
        return value.takeIf { isValidId(it) }
    }

    fun long(column: String, required: Boolean = true): Long? {
        val value = raw(column).trim()
        if (value.isEmpty()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        val digits = value.removePrefix("-")
        val wellFormed = digits.isNotEmpty() && digits.length <= MAX_DIGITS && digits.all { it in '0'..'9' }
        val parsed = if (wellFormed) value.toLongOrNull() else null
        if (parsed == null) fail(column, ImportIssueReason.InvalidNumber)
        return parsed
    }

    fun amount(column: String): Long? {
        val value = long(column) ?: return null
        if (abs(value) > FinanceLimits.MAX_AMOUNT_CENTS) {
            fail(column, ImportIssueReason.AmountOutOfRange)
            return null
        }
        return value
    }

    fun counterAmount(column: String): Long? {
        if (column !in index) return null
        val value = long(column, required = false) ?: return null
        when {
            value <= 0L -> fail(column, ImportIssueReason.InvalidCounterAmount)
            value > FinanceLimits.MAX_AMOUNT_CENTS -> fail(column, ImportIssueReason.AmountOutOfRange)
            else -> return value
        }
        return null
    }

    fun optionalBool(column: String): Boolean? {
        if (column !in index) return null
        return when (raw(column).trim().lowercase()) {
            "" -> null
            "true", "1", "sim", "verdadeiro", "yes" -> true
            "false", "0", "nao", "não", "falso", "no" -> false
            else -> {
                fail(column, ImportIssueReason.InvalidBoolean)
                null
            }
        }
    }

    fun int(column: String, required: Boolean = true): Int? {
        val value = long(column, required) ?: return null
        if (value !in 0..MAX_SMALL_INT) {
            fail(column, ImportIssueReason.InvalidNumber)
            return null
        }
        return value.toInt()
    }

    fun date(column: String, required: Boolean = true): LocalDate? {
        val value = raw(column).trim()
        if (value.isEmpty()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        val parsed = parseDate(value)
        if (parsed == null) {
            fail(column, ImportIssueReason.InvalidDate)
            return null
        }
        if (parsed.year !in FinanceExchange.MIN_YEAR..FinanceExchange.MAX_YEAR) {
            fail(column, ImportIssueReason.DateOutOfRange)
            return null
        }
        return parsed
    }

    fun month(column: String, required: Boolean = true): YearMonth? {
        val value = raw(column).trim()
        if (value.isEmpty()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        val parsed = parseMonth(value)
        if (parsed == null) {
            fail(column, ImportIssueReason.InvalidDate)
            return null
        }
        if (parsed.year !in FinanceExchange.MIN_YEAR..FinanceExchange.MAX_YEAR) {
            fail(column, ImportIssueReason.DateOutOfRange)
            return null
        }
        return parsed
    }

    fun instant(column: String, required: Boolean = true): Instant? {
        val value = raw(column).trim()
        if (value.isEmpty()) {
            if (required) fail(column, ImportIssueReason.MissingValue)
            return null
        }
        val parsed = if (value.contains('T')) {
            try {
                Instant.parse(value)
            } catch (_: IllegalArgumentException) {
                null
            }
        } else {
            null
        }
        when {
            parsed == null -> fail(column, ImportIssueReason.InvalidTimestamp)
            parsed < earliestInstant -> fail(column, ImportIssueReason.DateOutOfRange)
            else -> return minOf(parsed, now)
        }
        return null
    }

    fun bool(column: String): Boolean? {
        val result = when (raw(column).trim().lowercase()) {
            "true", "1", "sim", "verdadeiro", "yes" -> true
            "false", "0", "nao", "não", "falso", "no" -> false
            "" -> {
                fail(column, ImportIssueReason.MissingValue)
                return null
            }
            else -> null
        }
        if (result == null) fail(column, ImportIssueReason.InvalidBoolean)
        return result
    }

    fun <E : Enum<E>> choice(column: String, entries: List<E>): E? {
        val value = raw(column).trim()
        if (value.isEmpty()) {
            fail(column, ImportIssueReason.MissingValue)
            return null
        }
        val found = entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
        if (found == null) fail(column, ImportIssueReason.InvalidChoice)
        return found
    }

    fun settled(): Boolean? =
        if ("settled" in index) bool("settled") else date("settled_on", required = false) != null

    fun has(column: String) = raw(column).isNotBlank()

    fun rule(error: FinanceError) = fail(null, ImportIssueReason.BrokenRule, rule = error)
}

private const val MAX_DIGITS = 18
private const val MAX_SMALL_INT = 1_000_000L

private fun isValidId(value: String) =
    value.length in 1..FinanceExchange.ID_MAX_LENGTH &&
        value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }

private fun parseDate(text: String): LocalDate? = try {
    if (text.length == ISO_DATE_LENGTH && text[4] == '-' && text[7] == '-') LocalDate.parse(text) else null
} catch (_: IllegalArgumentException) {
    null
}

private fun parseMonth(text: String): YearMonth? = try {
    if (text.length == ISO_MONTH_LENGTH && text[4] == '-') YearMonth.parse(text) else null
} catch (_: IllegalArgumentException) {
    null
}

private const val ISO_DATE_LENGTH = 10
private const val ISO_MONTH_LENGTH = 7

private fun accountOf(c: Cells): FinancialAccount? {
    val id = c.id("id")
    val name = c.text("name")
    val sigla = c.text("sigla")
    val kind = c.choice("kind", AccountKind.entries)
    val currency = c.text("currency")?.trim()?.uppercase()
    val opening = c.amount("opening_balance_cents")
    val openingDate = c.date("opening_date")
    val include = c.bool("include_in_total")
    val settle = c.date("settle_installments_from", required = false)
    val closingDay = c.closingDay("statement_closing_day")
    val ispb = c.text("institution_ispb", required = false)
    val archived = c.instant("archived_at", required = false)
    val created = c.instant("created_at")
    val updated = c.instant("updated_at")
    if (!c.ok) return null
    if ((settle != null || closingDay != null) && !kind!!.allowsInstallmentSettlement) {
        c.fail("settle_installments_from", ImportIssueReason.SettlementNotAllowed)
        return null
    }
    if ((closingDay == null) != (settle == null)) {
        c.fail("statement_closing_day", ImportIssueReason.InvalidClosingDay)
        return null
    }
    val account = FinancialAccount(
        id = id!!, name = name!!, sigla = sigla!!, kind = kind!!, currency = currency!!,
        openingBalanceCents = opening!!, openingDate = openingDate!!, includeInTotal = include!!,
        settleInstallmentsFrom = settle, statementClosingDay = closingDay, institutionIspb = ispb,
        archivedAt = archived,
        createdAt = created!!, updatedAt = updated!!,
    )
    return account.validated().orFail(c)
}

private fun categoryOf(c: Cells): Category? {
    val id = c.id("id")
    val name = c.text("name")
    val sigla = c.text("sigla")
    val flow = c.choice("flow", CategoryFlow.entries)
    val key = c.text("system_key", required = false)?.trim()
    val created = c.instant("created_at")
    val updated = c.instant("updated_at")
    val icon = c.iconKey("icon")
    if (!c.ok) return null
    if (key != null && DefaultCategory.fromKey(key) == null) {
        c.fail("system_key", ImportIssueReason.InvalidSystemKey)
        return null
    }
    val category = Category(id!!, name!!, sigla!!, flow!!, key, created!!, updated!!, icon)
    return category.validated().orFail(c)
}

private fun seriesOf(c: Cells): TransactionSeries? {
    val id = c.id("id")
    val kind = c.choice("kind", SeriesKind.entries)
    val description = c.text("description", required = false, multiline = true).orEmpty()
    val account = c.id("account_id")
    val category = c.id("category_id")
    val excluded = c.bool("excluded_from_totals")
    val amount = c.amount("amount_cents")
    val currency = c.text("currency")?.trim()?.uppercase()
    val installments = c.int("installments", required = false)
    val start = c.date("start_date")
    val end = c.date("end_date", required = false)
    val day = c.int("day_of_month")
    val created = c.instant("created_at")
    val updated = c.instant("updated_at")
    val autoSettle = c.optionalBool("auto_settle")
    if (!c.ok) return null
    val series = TransactionSeries(
        id = id!!, kind = kind!!, description = description, accountId = account!!, categoryId = category!!,
        excludedFromTotals = excluded!!, amountCents = amount!!, currency = currency!!, installments = installments,
        startDate = start!!, endDate = end, dayOfMonth = day!!, createdAt = created!!, updatedAt = updated!!,
        autoSettle = autoSettle ?: true,
    )
    return series.validated().orFail(c)
}

private fun tombstoneOf(c: Cells): TransactionRow? {
    val id = c.id("id")
    val seriesId = c.id("series_id")
    val month = c.month("occurrence_month")
    val deletedAt = c.instant("deleted_at")
    if (!c.ok) return null
    return TransactionRow.Dead(Tombstone(id!!, seriesId!!, month!!, deletedAt!!))
}

private fun transactionOf(c: Cells): TransactionRow? {
    if (c.has("deleted_at")) return tombstoneOf(c)
    val id = c.id("id")
    val type = c.choice("type", TransactionType.entries)
    val amount = c.amount("amount_cents")
    val date = c.date("date")
    val settled = c.settled()
    val account = c.id("account_id")
    val counter = c.id("counter_account_id", required = false)
    val category = c.id("category_id", required = false)
    val currency = c.text("currency")?.trim()?.uppercase()
    val description = c.text("description", required = false, multiline = true).orEmpty()
    val excluded = c.bool("excluded_from_totals")
    val seriesId = c.id("series_id", required = false)
    val installment = c.int("installment_number", required = false)
    val month = c.month("occurrence_month", required = false)
    val autoSettle = c.bool("auto_settle")
    val created = c.instant("created_at")
    val updated = c.instant("updated_at")
    val counterAmount = c.counterAmount("counter_amount_cents")
    val nextStatement = c.optionalBool("on_next_statement")
    if (!c.ok) return null
    if (nextStatement == true && installment == null) {
        c.fail("on_next_statement", ImportIssueReason.UnexpectedNextStatement)
        return null
    }
    if (counterAmount != null && type != TransactionType.TRANSFER) {
        c.fail("counter_amount_cents", ImportIssueReason.UnexpectedCounterAmount)
        return null
    }
    val transaction = FinancialTransaction(
        id = id!!, type = type!!, amountCents = amount!!, date = date!!, settled = settled!!, accountId = account!!,
        counterAccountId = counter, counterAmountCents = counterAmount, categoryId = category, currency = currency!!,
        description = description,
        excludedFromTotals = excluded!!, seriesId = seriesId, installmentNumber = installment,
        occurrenceMonth = month, autoSettle = autoSettle!!, onNextStatement = nextStatement == true,
        createdAt = created!!, updatedAt = updated!!,
    )
    val declared = nextStatement != null || installment == null
    return transaction.validated().orFail(c)?.let { TransactionRow.Live(it, declared) }
}

private fun <T> FinanceResult<T>.orFail(c: Cells): T? = when (this) {
    is FinanceResult.Success -> value
    is FinanceResult.Failure -> {
        c.rule(error)
        null
    }
}
