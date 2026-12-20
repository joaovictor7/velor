package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Instant

/**
 * Who owns the open database. Two owners are equal when they are the same user's database; it never prints the key,
 * so it can sit in a preview or a log line.
 */
class StorageOwner(private val key: String) {
    override fun equals(other: Any?) = other is StorageOwner && other.key == key

    override fun hashCode() = key.hashCode()

    override fun toString() = "StorageOwner"
}

/** A stored row with its deletion mark; [deletedAt] is null for a live row. Never prints its content. */
class StoredRecord<out T>(val value: T, val deletedAt: Instant? = null) {
    override fun toString() = "StoredRecord(deleted=${deletedAt != null})"
}

/**
 * Every row of the user's database, deleted ones included, read in one transaction. [unreadRecords] counts the rows
 * left out because they could not be read; while there are any, nothing is exported or imported. Never prints its
 * content.
 */
class FinanceSnapshot(
    val accounts: List<StoredRecord<FinancialAccount>>,
    val categories: List<StoredRecord<Category>>,
    val series: List<StoredRecord<TransactionSeries>>,
    val transactions: List<StoredRecord<FinancialTransaction>>,
    val owner: StorageOwner = StorageOwner(""),
    val unreadRecords: Int = 0,
) {
    fun live() = FinanceSnapshot(
        accounts.filter { it.deletedAt == null },
        categories.filter { it.deletedAt == null },
        series.filter { it.deletedAt == null },
        transactions.filter { it.deletedAt == null },
        owner,
        unreadRecords,
    )

    override fun toString() =
        "FinanceSnapshot(accounts=${accounts.size}, categories=${categories.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

/**
 * [restore] brings the stored deleted row back before [value] is written over it; [deletedAt] writes it already
 * deleted (only for a row that does not exist yet).
 */
class ImportRow<out T>(val value: T, val restore: Boolean, val deletedAt: Instant? = null) {
    override fun toString() = "ImportRow(restore=$restore, deleted=${deletedAt != null})"
}

/** Everything one import writes, at [at], in one atomic operation. Never prints its content. */
class ImportWrites(
    val accounts: List<ImportRow<FinancialAccount>> = emptyList(),
    val categories: List<ImportRow<Category>> = emptyList(),
    val series: List<ImportRow<TransactionSeries>> = emptyList(),
    val transactions: List<ImportRow<FinancialTransaction>> = emptyList(),
    val at: Instant,
) {
    val isEmpty get() = accounts.isEmpty() && categories.isEmpty() && series.isEmpty() && transactions.isEmpty()

    override fun toString() =
        "ImportWrites(accounts=${accounts.size}, categories=${categories.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

class ImportDecision<out R>(val writes: ImportWrites, val result: R)

enum class ImportIssueReason {
    NotAZip,
    ZipEncrypted,
    ZipUnsupported,
    ZipCorrupt,
    ArchiveTooLarge,
    ContentTooLarge,
    TooManyEntries,
    MissingFile,
    DuplicateFile,
    NotUtf8,
    MalformedCsv,
    EmptyFile,
    DelimiterAmbiguous,
    MissingColumn,
    DuplicateColumn,
    TooManyRows,
    WrongCellCount,
    MissingFormat,
    InvalidFormat,
    UnsupportedFormatVersion,
    MissingValue,
    InvalidId,
    DuplicateId,
    InvalidNumber,
    InvalidDate,
    InvalidTimestamp,
    InvalidBoolean,
    InvalidChoice,
    InvalidText,
    AmountOutOfRange,
    DateOutOfRange,
    BrokenRule,
    UnknownAccount,
    UnknownCategory,
    UnknownSeries,
    CategoryFlowMismatch,
    CategoryFlowInUse,
    DuplicateSystemKey,
    InvalidSystemKey,
    SeriesLinkMismatch,
    DuplicateInstallment,
    DuplicateOccurrenceMonth,
    SameTimestampDifferentContent,
    SettlementNotAllowed,
    InvalidClosingDay,
    UnsupportedCurrency,
    CurrencyLocked,
    CurrencyMismatch,
    MissingCounterAmount,
    InvalidCounterAmount,
    UnexpectedCounterAmount,
    UnexpectedNextStatement,
    StorageChanged,
    NotReadBack,
    UnreadRecords,
}

/**
 * One reason the file cannot be imported. [file] is null for the archive itself; [row] counts records of the CSV with
 * the header as row 1, the number a spreadsheet shows; [number] is the format version found or the limit exceeded.
 * Never carries text from the file.
 */
data class ImportIssue(
    val file: ExchangeFile?,
    val row: Int?,
    val column: String?,
    val reason: ImportIssueReason,
    val rule: FinanceError? = null,
    val number: Long? = null,
)

data class ImportCounts(
    val created: Int = 0,
    val updated: Int = 0,
    val restored: Int = 0,
    val olderIgnored: Int = 0,
    val unchanged: Int = 0,
) {
    val changed get() = created + updated + restored
    val total get() = changed + olderIgnored + unchanged
}

data class ImportSummary(
    val accounts: ImportCounts = ImportCounts(),
    val categories: ImportCounts = ImportCounts(),
    val series: ImportCounts = ImportCounts(),
    val transactions: ImportCounts = ImportCounts(),
    val systemCategoriesMapped: Int = 0,
    val repeatedSiglas: Int = 0,
    val deletedOccurrences: Int = 0,
    val uncategorizedTransactions: Int = 0,
    val movedSeries: Int = 0,
) {
    val changed get() = accounts.changed + categories.changed + series.changed + transactions.changed +
        deletedOccurrences
}

/** What the file would do. Never prints its content. */
class ImportPreview internal constructor(
    val summary: ImportSummary,
    val issues: List<ImportIssue>,
    val issueTotal: Int,
    val ignoredEntries: Int,
    val ignoredColumns: Int,
    internal val parsed: ParsedImport?,
    internal val owner: StorageOwner,
) {
    val canImport get() = issueTotal == 0 && parsed != null && summary.changed > 0
    val hasIssues get() = issueTotal > 0

    override fun toString() = "ImportPreview(summary=$summary, issues=$issueTotal)"
}

sealed interface ImportResult {
    /** [changedSincePreview] tells that the database changed after the preview and the recount differs from it. */
    data class Imported(val summary: ImportSummary, val changedSincePreview: Boolean) : ImportResult

    data class Rejected(val issues: List<ImportIssue>, val issueTotal: Int) : ImportResult
}

/** The file to share. [bytes] is a zip with the four CSV files; it is not encrypted. */
class ExportedData(
    val fileName: String,
    val bytes: ByteArray,
    val accounts: Int,
    val categories: Int,
    val series: Int,
    val transactions: Int,
    val deletedOccurrences: Int,
) {
    val encrypted get() = false

    override fun toString() =
        "ExportedData(accounts=$accounts, categories=$categories, series=$series, transactions=$transactions, " +
            "deletedOccurrences=$deletedOccurrences)"
}

sealed interface ExportResult {
    class Ready(val data: ExportedData) : ExportResult {
        override fun toString() = "Ready($data)"
    }

    class Failed(val issues: List<ImportIssue>, val issueTotal: Int) : ExportResult {
        override fun toString() = "Failed(issues=$issueTotal)"
    }
}
