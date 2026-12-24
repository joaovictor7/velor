package app.velor.core.data.mapper

import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

internal fun FinancialAccount.toEntity() = AccountEntity(
    id = id,
    name = name,
    sigla = sigla,
    kind = kind.name,
    currency = currency,
    openingBalanceCents = openingBalanceCents,
    openingDate = openingDate.toString(),
    includeInTotal = includeInTotal,
    settleInstallmentsFrom = settleInstallmentsFrom?.toString(),
    statementClosingDay = statementClosingDay,
    institutionIspb = institutionIspb,
    archivedAt = archivedAt?.toEpochMilliseconds(),
    createdAt = createdAt.toEpochMilliseconds(),
    updatedAt = updatedAt.toEpochMilliseconds(),
)

private val LEGACY_ACCOUNT_KINDS = mapOf("CREDIT_CARD" to AccountKind.OTHER.name)

private val LEGACY_SERIES_KINDS = mapOf("INSTALLMENTS" to SeriesKind.INSTALLMENT.name)

internal fun AccountEntity.toDomain() = FinancialAccount(
    id = id,
    name = name,
    sigla = sigla,
    kind = AccountKind.valueOf(LEGACY_ACCOUNT_KINDS[kind] ?: kind),
    currency = currency,
    openingBalanceCents = openingBalanceCents,
    openingDate = LocalDate.parse(openingDate),
    includeInTotal = includeInTotal,
    settleInstallmentsFrom = settleInstallmentsFrom?.let(LocalDate::parse),
    statementClosingDay = statementClosingDay,
    institutionIspb = institutionIspb,
    archivedAt = archivedAt?.let(Instant::fromEpochMilliseconds),
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
)

internal fun Category.toEntity() = CategoryEntity(
    id = id,
    name = name,
    sigla = sigla,
    flow = flow.name,
    systemKey = systemKey,
    createdAt = createdAt.toEpochMilliseconds(),
    updatedAt = updatedAt.toEpochMilliseconds(),
    icon = icon,
)

internal fun CategoryEntity.toDomain() = Category(
    id = id,
    name = name,
    sigla = sigla,
    flow = CategoryFlow.valueOf(flow),
    systemKey = systemKey,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
    icon = icon,
)

internal fun FinancialTransaction.toEntity() = TransactionEntity(
    id = id,
    type = type.name,
    amountCents = amountCents,
    date = date.toString(),
    settled = settled,
    accountId = accountId,
    counterAccountId = counterAccountId,
    counterAmountCents = counterAmountCents,
    categoryId = categoryId,
    currency = currency,
    description = description,
    excludedFromTotals = excludedFromTotals,
    seriesId = seriesId,
    installmentNumber = installmentNumber,
    occurrenceMonth = occurrenceMonth?.toString(),
    autoSettle = autoSettle,
    onNextStatement = onNextStatement,
    createdAt = createdAt.toEpochMilliseconds(),
    updatedAt = updatedAt.toEpochMilliseconds(),
)

internal fun TransactionEntity.toDomain() = FinancialTransaction(
    id = id,
    type = TransactionType.valueOf(type),
    amountCents = amountCents,
    date = LocalDate.parse(date),
    settled = settled,
    accountId = accountId,
    counterAccountId = counterAccountId,
    counterAmountCents = counterAmountCents,
    categoryId = categoryId,
    currency = currency,
    description = description,
    excludedFromTotals = excludedFromTotals,
    seriesId = seriesId,
    installmentNumber = installmentNumber,
    occurrenceMonth = occurrenceMonth?.let(YearMonth::parse),
    autoSettle = autoSettle,
    onNextStatement = onNextStatement,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
)

internal fun TransactionSeries.toEntity() = TransactionSeriesEntity(
    id = id,
    kind = kind.name,
    description = description,
    accountId = accountId,
    categoryId = categoryId,
    excludedFromTotals = excludedFromTotals,
    amountCents = amountCents,
    currency = currency,
    installments = installments,
    startDate = startDate.toString(),
    endDate = endDate?.toString(),
    dayOfMonth = dayOfMonth,
    autoSettle = autoSettle,
    createdAt = createdAt.toEpochMilliseconds(),
    updatedAt = updatedAt.toEpochMilliseconds(),
)

internal fun TransactionSeriesEntity.toDomain() = TransactionSeries(
    id = id,
    kind = SeriesKind.valueOf(LEGACY_SERIES_KINDS[kind] ?: kind),
    description = description,
    accountId = accountId,
    categoryId = categoryId,
    excludedFromTotals = excludedFromTotals,
    amountCents = amountCents,
    currency = currency,
    installments = installments,
    startDate = LocalDate.parse(startDate),
    endDate = endDate?.let(LocalDate::parse),
    dayOfMonth = dayOfMonth,
    autoSettle = autoSettle,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
)

internal class ReadableRows<out T>(val rows: List<T>, val errorTypes: List<String>)

internal fun <E, T> List<E>.readable(table: String, convert: (E) -> T): ReadableRows<T> {
    val errors = ArrayList<String>()
    val rows = mapNotNull { entity ->
        try {
            convert(entity)
        } catch (error: IllegalArgumentException) {
            errors += "$table:${error::class.simpleName ?: "IllegalArgumentException"}"
            null
        }
    }
    return ReadableRows(rows, errors)
}

internal fun <E, T> List<E>.readableOrSkipped(convert: (E) -> T): List<T> = readable("", convert).rows

internal fun <E, T> E?.readableOrNull(convert: (E) -> T): T? =
    this?.let { listOf(it).readableOrSkipped(convert).firstOrNull() }
