package app.velor.core.domain.finance.exchange

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val NANOS_PER_MILLI = 1_000_000

internal fun Instant.toExchangeText(): String {
    val dateTime = toLocalDateTime(TimeZone.UTC)
    fun two(value: Int) = value.toString().padStart(2, '0')
    val millis = (dateTime.nanosecond / NANOS_PER_MILLI).toString().padStart(3, '0')
    return "${dateTime.date}T${two(dateTime.hour)}:${two(dateTime.minute)}:${two(dateTime.second)}.${millis}Z"
}

private fun Instant?.orEmpty() = this?.toExchangeText().orEmpty()

private fun Boolean.text() = if (this) "true" else "false"

internal class Tombstone(
    val id: String,
    val seriesId: String,
    val month: YearMonth,
    val deletedAt: Instant,
)

internal class ExportContent(
    val accounts: List<FinancialAccount>,
    val categories: List<Category>,
    val tags: List<Tag>,
    val series: List<TransactionSeries>,
    val transactions: List<FinancialTransaction>,
    val tombstones: List<Tombstone>,
)

internal fun exportContent(snapshot: FinanceSnapshot): ExportContent {
    val live = snapshot.live()
    val recurring = live.series.map { it.value }.filter { it.kind.isRecurring }.map { it.id }.toSet()
    val tombstones = snapshot.transactions.mapNotNull { stored ->
        val value = stored.value
        val month = value.occurrenceMonth
        val deletedAt = stored.deletedAt
        val seriesId = value.seriesId
        if (deletedAt != null && month != null && seriesId != null && seriesId in recurring) {
            Tombstone(value.id, seriesId, month, deletedAt)
        } else {
            null
        }
    }
    val tagIds = live.tags.mapTo(HashSet()) { it.value.id }
    return ExportContent(
        accounts = live.accounts.map { it.value.cleaned() }.sortedWith(compareBy({ it.createdAt }, { it.id })),
        categories = live.categories.map { it.value.cleaned() }.sortedWith(compareBy({ it.createdAt }, { it.id })),
        tags = live.tags.map { it.value.cleaned() }.sortedWith(compareBy({ it.createdAt }, { it.id })),
        series = live.series.map { it.value.copy(tagIds = it.value.tagIds.filter(tagIds::contains)).cleaned() }
            .sortedWith(compareBy({ it.createdAt }, { it.id })),
        transactions = live.transactions
            .map { it.value.copy(tagIds = it.value.tagIds.filter(tagIds::contains)).cleaned() }
            .sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })),
        tombstones = tombstones.sortedWith(compareBy({ it.seriesId }, { it.month }, { it.id })),
    )
}

internal fun encodeExport(content: ExportContent, today: LocalDate): Pair<ExportedData, ByteArray> {
    val version = FinanceExchange.FORMAT_VERSION.toString()
    val files = LinkedHashMap<ExchangeFile, StringBuilder>()
    ExchangeFile.entries.forEach { file ->
        files[file] = StringBuilder().also { it.append('\uFEFF').appendCsvRow(file.columns) }
    }
    content.accounts.forEach {
        files.getValue(ExchangeFile.ACCOUNTS).appendCsvRow(
            listOf(
                version, csvText(it.id), csvText(it.name), csvText(it.sigla), it.kind.name, csvText(it.currency),
                it.openingBalanceCents.toString(), it.openingDate.toString(), it.includeInTotal.text(),
                it.settleInstallmentsFrom?.toString().orEmpty(), csvText(it.institutionIspb),
                it.archivedAt.orEmpty(), it.createdAt.toExchangeText(), it.updatedAt.toExchangeText(),
                it.statementClosingDay?.toString().orEmpty(),
            ),
        )
    }
    content.categories.forEach {
        files.getValue(ExchangeFile.CATEGORIES).appendCsvRow(
            listOf(
                version, csvText(it.id), csvText(it.name), csvText(it.sigla), it.flow.name, csvText(it.systemKey),
                it.createdAt.toExchangeText(), it.updatedAt.toExchangeText(), csvText(it.icon),
            ),
        )
    }
    content.tags.forEach {
        files.getValue(ExchangeFile.TAGS).appendCsvRow(
            listOf(version, csvText(it.id), csvText(it.name), it.createdAt.toExchangeText(),
                it.updatedAt.toExchangeText()),
        )
    }
    val transactions = files.getValue(ExchangeFile.TRANSACTIONS)
    content.transactions.forEach {
        transactions.appendCsvRow(
            listOf(
                version, csvText(it.id), it.type.name, it.amountCents.toString(), it.date.toString(),
                it.settled.text(), csvText(it.accountId), csvText(it.counterAccountId),
                csvText(it.categoryId), it.tagIds.toExchangeCell(), csvText(it.currency), csvText(it.description),
                it.excludedFromTotals.text(),
                csvText(it.seriesId), it.installmentNumber?.toString().orEmpty(),
                it.occurrenceMonth?.toString().orEmpty(), it.autoSettle.text(), it.createdAt.toExchangeText(),
                it.updatedAt.toExchangeText(), "", it.counterAmountCents?.toString().orEmpty(),
                if (it.isInstallment) it.onNextStatement.text() else "",
            ),
        )
    }
    content.tombstones.forEach {
        val blank = List(TOMBSTONE_BLANKS_BEFORE_SERIES) { "" }
        transactions.appendCsvRow(
            listOf(version, csvText(it.id)) + blank + listOf(csvText(it.seriesId), "", it.month.toString()) +
                List(TOMBSTONE_BLANKS_BEFORE_DELETED) { "" } + it.deletedAt.toExchangeText() + "" + "",
        )
    }
    content.series.forEach {
        files.getValue(ExchangeFile.SERIES).appendCsvRow(
            listOf(
                version, csvText(it.id), it.kind.name, csvText(it.description), csvText(it.accountId),
                csvText(it.categoryId), it.tagIds.toExchangeCell(), it.excludedFromTotals.text(),
                it.amountCents.toString(),
                csvText(it.currency), it.installments?.toString().orEmpty(), it.startDate.toString(),
                it.endDate?.toString().orEmpty(), it.dayOfMonth.toString(), it.createdAt.toExchangeText(),
                it.updatedAt.toExchangeText(), it.autoSettle.text(),
            ),
        )
    }
    val zip = writeZip(files.map { (file, text) -> file.entryName to text.toString().encodeToByteArray() })
    val data = ExportedData(
        fileName = FinanceExchange.fileName(today),
        bytes = zip,
        accounts = content.accounts.size,
        categories = content.categories.size,
        series = content.series.size,
        transactions = content.transactions.size,
        deletedOccurrences = content.tombstones.size,
        tags = content.tags.size,
    )
    return data to zip
}

private fun List<String>.toExchangeCell() = csvText(joinToString(FinanceExchange.TAG_ID_SEPARATOR.toString()))

private const val TOMBSTONE_BLANKS_BEFORE_SERIES = 11
private const val TOMBSTONE_BLANKS_BEFORE_DELETED = 3

internal fun ExportContent.subjectOf(issue: ImportIssue): String? {
    val index = (issue.row ?: return null) - FIRST_RECORD_ROW
    return when (issue.file) {
        ExchangeFile.ACCOUNTS -> accounts.getOrNull(index)?.name
        ExchangeFile.CATEGORIES -> categories.getOrNull(index)?.name
        ExchangeFile.TAGS -> tags.getOrNull(index)?.name
        ExchangeFile.SERIES -> series.getOrNull(index)?.description
        ExchangeFile.TRANSACTIONS -> transactions.getOrNull(index)?.description
        null -> null
    }?.takeIf { it.isNotBlank() }
}

private const val FIRST_RECORD_ROW = 2

internal fun readsBackAs(content: ExportContent, bytes: ByteArray, now: Instant, log: IssueLog): Boolean {
    val parsed = parseImport(bytes, now, log).parsed
    if (parsed == null || log.total > 0) return false
    fun <T> same(expected: List<T>, actual: List<Parsed<T>>, id: (T) -> String) =
        expected.size == actual.size && expected.associateBy(id) == actual.associate { id(it.value) to it.value }
    return same(content.accounts.map { it.clampedTo(now) }, parsed.accounts) { it.id } &&
        same(content.categories.map { it.clampedTo(now) }, parsed.categories) { it.id } &&
        same(content.tags.map { it.clampedTo(now) }, parsed.tags) { it.id } &&
        same(content.series.map { it.clampedTo(now) }, parsed.series) { it.id } &&
        same(content.transactions.map { it.clampedTo(now) }, parsed.transactions) { it.id } &&
        content.tombstones.size == parsed.tombstones.size &&
        content.tombstones.associateBy { it.id }.let { byId ->
            parsed.tombstones.all { row ->
                val value = row.value
                val expected = byId[value.id]
                expected != null && expected.seriesId == value.seriesId && expected.month == value.month &&
                    minOf(expected.deletedAt, now) == value.deletedAt
            }
        }
}
