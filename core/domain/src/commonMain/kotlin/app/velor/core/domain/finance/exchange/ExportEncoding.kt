package app.velor.core.domain.finance.exchange

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private const val MILLIS_PER_NANO = 1_000_000

internal fun Instant.toExchangeText(): String {
    val dateTime = toLocalDateTime(TimeZone.UTC)
    fun two(value: Int) = value.toString().padStart(2, '0')
    val millis = (dateTime.nanosecond / MILLIS_PER_NANO).toString().padStart(3, '0')
    return "${dateTime.date}T${two(dateTime.hour)}:${two(dateTime.minute)}:${two(dateTime.second)}.${millis}Z"
}

private fun Instant?.orEmpty() = this?.toExchangeText().orEmpty()

private fun Boolean.text() = if (this) "true" else "false"

internal fun encodeExport(live: FinanceSnapshot, today: LocalDate): ExportedData {
    val version = FinanceExchange.FORMAT_VERSION.toString()
    val files = LinkedHashMap<ExchangeFile, StringBuilder>()
    ExchangeFile.entries.forEach { file ->
        files[file] = StringBuilder().also { it.append('\uFEFF').appendCsvRow(file.columns) }
    }
    live.accounts.map { it.value }.sortedWith(compareBy({ it.createdAt }, { it.id })).forEach {
        files.getValue(ExchangeFile.ACCOUNTS).appendCsvRow(
            listOf(
                version, csvText(it.id), csvText(it.name), csvText(it.sigla), it.kind.name, csvText(it.currency),
                it.openingBalanceCents.toString(), it.openingDate.toString(), it.includeInTotal.text(),
                it.settleInstallmentsFrom?.toString().orEmpty(), csvText(it.institutionIspb),
                it.archivedAt.orEmpty(), it.createdAt.toExchangeText(), it.updatedAt.toExchangeText(),
            ),
        )
    }
    live.categories.map { it.value }.sortedWith(compareBy({ it.createdAt }, { it.id })).forEach {
        files.getValue(ExchangeFile.CATEGORIES).appendCsvRow(
            listOf(
                version, csvText(it.id), csvText(it.name), csvText(it.sigla), it.flow.name, csvText(it.systemKey),
                it.createdAt.toExchangeText(), it.updatedAt.toExchangeText(),
            ),
        )
    }
    live.transactions.map { it.value }.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })).forEach {
        files.getValue(ExchangeFile.TRANSACTIONS).appendCsvRow(
            listOf(
                version, csvText(it.id), it.type.name, it.amountCents.toString(), it.date.toString(),
                it.settledOn?.toString().orEmpty(), csvText(it.accountId), csvText(it.counterAccountId),
                csvText(it.categoryId), csvText(it.currency), csvText(it.description), it.excludedFromTotals.text(),
                csvText(it.seriesId), it.installmentNumber?.toString().orEmpty(),
                it.occurrenceMonth?.toString().orEmpty(), it.autoSettle.text(), it.createdAt.toExchangeText(),
                it.updatedAt.toExchangeText(),
            ),
        )
    }
    live.series.map { it.value }.sortedWith(compareBy({ it.createdAt }, { it.id })).forEach {
        files.getValue(ExchangeFile.SERIES).appendCsvRow(
            listOf(
                version, csvText(it.id), it.kind.name, csvText(it.description), csvText(it.accountId),
                csvText(it.categoryId), it.excludedFromTotals.text(), it.amountCents.toString(),
                csvText(it.currency), it.installments?.toString().orEmpty(), it.startDate.toString(),
                it.endDate?.toString().orEmpty(), it.dayOfMonth.toString(), it.createdAt.toExchangeText(),
                it.updatedAt.toExchangeText(),
            ),
        )
    }
    val zip = writeZip(files.map { (file, text) -> file.entryName to text.toString().encodeToByteArray() })
    return ExportedData(
        fileName = FinanceExchange.fileName(today),
        bytes = zip,
        accounts = live.accounts.size,
        categories = live.categories.size,
        series = live.series.size,
        transactions = live.transactions.size,
    )
}

