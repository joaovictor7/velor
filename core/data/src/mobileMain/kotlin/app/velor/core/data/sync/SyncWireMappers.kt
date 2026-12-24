package app.velor.core.data.sync

import app.velor.contract.error.FieldErrorDto
import app.velor.contract.sync.SyncAccountChange
import app.velor.contract.sync.SyncAccountRecord
import app.velor.contract.sync.SyncCategoryChange
import app.velor.contract.sync.SyncCategoryRecord
import app.velor.contract.sync.SyncEntity
import app.velor.contract.sync.SyncIgnoredReason
import app.velor.contract.sync.SyncItemResult as WireResult
import app.velor.contract.sync.SyncPreferencesChange
import app.velor.contract.sync.SyncPullResponse
import app.velor.contract.sync.SyncPushRequest
import app.velor.contract.sync.SyncRowStatus
import app.velor.contract.sync.SyncSeriesChange
import app.velor.contract.sync.SyncSeriesRecord
import app.velor.contract.sync.SyncTransactionChange
import app.velor.contract.sync.SyncTransactionRecord
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.sync.FieldProblem
import app.velor.core.domain.finance.sync.ServerPreference
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.SyncIgnoreReason
import app.velor.core.domain.finance.sync.SyncItemResult
import app.velor.core.domain.finance.sync.SyncItemStatus
import app.velor.core.domain.finance.sync.SyncPage
import app.velor.core.domain.finance.sync.SyncPush
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

internal const val SYNC_SCHEMA_VERSION = 2

internal fun SyncPush.toRequest() = SyncPushRequest(
    schemaVersion = SYNC_SCHEMA_VERSION,
    pullCursor = pullCursor,
    categories = categories.map { change ->
        val item = change.value
        SyncCategoryChange(
            id = item.id,
            name = item.name.trim(),
            sigla = item.sigla.trim(),
            flow = item.flow.name,
            systemKey = item.systemKey.trimmedOrNull(),
            icon = item.icon.trimmedOrNull(),
            createdAt = item.createdAt.toEpochMilliseconds(),
            updatedAt = item.updatedAt.toEpochMilliseconds(),
            deletedAt = change.deletedAt?.toEpochMilliseconds(),
            baseVersion = change.baseVersion,
            generated = change.generated,
        )
    },
    accounts = accounts.map { change ->
        val item = change.value
        SyncAccountChange(
            id = item.id,
            name = item.name.trim(),
            sigla = item.sigla.trim(),
            kind = item.kind.name,
            currency = item.currency,
            openingBalanceCents = item.openingBalanceCents,
            openingDate = item.openingDate.toString(),
            includeInTotal = item.includeInTotal,
            settleInstallmentsFrom = item.settleInstallmentsFrom?.toString(),
            institutionIspb = item.institutionIspb.trimmedOrNull(),
            statementClosingDay = item.statementClosingDay,
            archivedAt = item.archivedAt?.toEpochMilliseconds(),
            createdAt = item.createdAt.toEpochMilliseconds(),
            updatedAt = item.updatedAt.toEpochMilliseconds(),
            deletedAt = change.deletedAt?.toEpochMilliseconds(),
            baseVersion = change.baseVersion,
            generated = change.generated,
        )
    },
    series = series.map { change ->
        val item = change.value
        SyncSeriesChange(
            id = item.id,
            kind = item.kind.name,
            description = item.description.trim(),
            accountId = item.accountId,
            categoryId = item.categoryId,
            excludedFromTotals = item.excludedFromTotals,
            amountCents = item.amountCents,
            currency = item.currency,
            installments = item.installments,
            startDate = item.startDate.toString(),
            endDate = item.endDate?.toString(),
            dayOfMonth = item.dayOfMonth,
            createdAt = item.createdAt.toEpochMilliseconds(),
            updatedAt = item.updatedAt.toEpochMilliseconds(),
            deletedAt = change.deletedAt?.toEpochMilliseconds(),
            baseVersion = change.baseVersion,
            generated = change.generated,
        )
    },
    transactions = transactions.map { change ->
        val item = change.value
        SyncTransactionChange(
            id = item.id,
            type = item.type.name,
            amountCents = item.amountCents,
            date = item.date.toString(),
            settled = item.settled,
            accountId = item.accountId,
            counterAccountId = item.counterAccountId,
            counterAmountCents = item.counterAmountCents,
            categoryId = item.categoryId,
            currency = item.currency,
            description = item.description.trim(),
            excludedFromTotals = item.excludedFromTotals,
            seriesId = item.seriesId,
            installmentNumber = item.installmentNumber,
            occurrenceMonth = item.occurrenceMonth?.toString(),
            autoSettle = item.autoSettle,
            onNextStatement = item.onNextStatement,
            createdAt = item.createdAt.toEpochMilliseconds(),
            updatedAt = item.updatedAt.toEpochMilliseconds(),
            deletedAt = change.deletedAt?.toEpochMilliseconds(),
            baseVersion = change.baseVersion,
            generated = change.generated,
        )
    },
    preferences = preferences?.let {
        SyncPreferencesChange(it.principalCurrency, it.updatedAt.toEpochMilliseconds(), it.baseVersion)
    },
)

private fun String?.trimmedOrNull() = this?.trim()?.ifEmpty { null }

internal fun WireResult.toDomain() = SyncItemResult(
    table = when (entity) {
        SyncEntity.CATEGORY -> SyncTable.CATEGORY
        SyncEntity.ACCOUNT -> SyncTable.ACCOUNT
        SyncEntity.SERIES -> SyncTable.SERIES
        SyncEntity.TRANSACTION -> SyncTable.TRANSACTION
        SyncEntity.PREFERENCES -> SyncTable.PREFERENCES
        SyncEntity.UNKNOWN -> throw SyncRemoteException.UpdateRequired()
    },
    id = id,
    status = when (status) {
        SyncRowStatus.ACCEPTED -> SyncItemStatus.ACCEPTED
        SyncRowStatus.IGNORED -> SyncItemStatus.IGNORED
        SyncRowStatus.INVALID -> SyncItemStatus.INVALID
        SyncRowStatus.UNKNOWN -> throw SyncRemoteException.UpdateRequired()
    },
    version = version,
    reason = reason?.let {
        when (it) {
            SyncIgnoredReason.DELETED -> SyncIgnoreReason.DELETED
            SyncIgnoredReason.ALREADY_EXISTS -> SyncIgnoreReason.ALREADY_EXISTS
            SyncIgnoredReason.STALE_RESTORE, SyncIgnoredReason.UNKNOWN -> SyncIgnoreReason.OTHER
        }
    },
    problems = errors.map(FieldErrorDto::toDomain),
)

private fun FieldErrorDto.toDomain() = FieldProblem(field, code)

internal fun SyncPullResponse.toDomain() = SyncPage(
    categories = categories.map { it.toDomain() },
    accounts = accounts.map { it.toDomain() },
    series = series.map { it.toDomain() },
    transactions = transactions.map { it.toDomain() },
    preferences = preferences?.let {
        ServerPreference(it.principalCurrency, instant(it.updatedAt), it.version)
    },
    nextCursor = nextCursor,
    hasMore = hasMore,
)

private fun SyncCategoryRecord.toDomain() = ServerRecord(
    value = Category(
        id = id,
        name = name,
        sigla = sigla,
        flow = kindOf(CategoryFlow.entries, flow).value,
        systemKey = systemKey,
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
        icon = icon,
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
    rawKind = kindOf(CategoryFlow.entries, flow).raw,
)

private fun SyncAccountRecord.toDomain() = ServerRecord(
    value = FinancialAccount(
        id = id,
        name = name,
        sigla = sigla,
        kind = kindOf(AccountKind.entries, kind).value,
        currency = currency,
        openingBalanceCents = openingBalanceCents,
        openingDate = date(openingDate),
        includeInTotal = includeInTotal,
        settleInstallmentsFrom = settleInstallmentsFrom?.let(::date),
        statementClosingDay = statementClosingDay,
        institutionIspb = institutionIspb,
        archivedAt = archivedAt?.let(::instant),
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
    rawKind = kindOf(AccountKind.entries, kind).raw,
)

private fun SyncSeriesRecord.toDomain() = ServerRecord(
    value = TransactionSeries(
        id = id,
        kind = kindOf(SeriesKind.entries, kind).value,
        description = description,
        accountId = accountId,
        categoryId = categoryId,
        excludedFromTotals = excludedFromTotals,
        amountCents = amountCents,
        currency = currency,
        installments = installments,
        startDate = date(startDate),
        endDate = endDate?.let(::date),
        dayOfMonth = dayOfMonth,
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
    rawKind = kindOf(SeriesKind.entries, kind).raw,
)

private fun SyncTransactionRecord.toDomain() = ServerRecord(
    value = FinancialTransaction(
        id = id,
        type = kindOf(TransactionType.entries, type).value,
        amountCents = amountCents,
        date = date(date),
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
        occurrenceMonth = occurrenceMonth?.let(::month),
        autoSettle = autoSettle,
        onNextStatement = onNextStatement,
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
    rawKind = kindOf(TransactionType.entries, type).raw,
)

private class Kind<E>(val value: E, val raw: String?)

private fun <E : Enum<E>> kindOf(entries: List<E>, stored: String): Kind<E> {
    val known = entries.firstOrNull { it.name == stored }
    return if (known != null) Kind(known, null) else Kind(entries.first(), stored)
}

private fun instant(millis: Long) = Instant.fromEpochMilliseconds(millis)

private fun date(text: String) = try {
    LocalDate.parse(text)
} catch (error: IllegalArgumentException) {
    throw SyncRemoteException.ServerFailure("Malformed date in a synchronized row")
}

private fun month(text: String) = try {
    YearMonth.parse(text)
} catch (error: IllegalArgumentException) {
    throw SyncRemoteException.ServerFailure("Malformed month in a synchronized row")
}
