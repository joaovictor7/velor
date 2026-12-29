package app.velor.core.data.sync

import app.velor.contract.error.FieldErrorDto
import app.velor.contract.sync.SyncAccountChange
import app.velor.contract.sync.SyncAccountRecord
import app.velor.contract.sync.SyncCategoryChange
import app.velor.contract.sync.SyncCategoryRecord
import app.velor.contract.sync.SyncEntity
import app.velor.contract.sync.SyncIgnoredReason
import app.velor.contract.sync.SyncPreferencesChange
import app.velor.contract.sync.SyncPullResponse
import app.velor.contract.sync.SyncPushRequest
import app.velor.contract.sync.SyncRowStatus
import app.velor.contract.sync.SyncSeriesChange
import app.velor.contract.sync.SyncSeriesRecord
import app.velor.contract.sync.SyncTagChange
import app.velor.contract.sync.SyncTagRecord
import app.velor.contract.sync.SyncTransactionChange
import app.velor.contract.sync.SyncTransactionRecord
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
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
import app.velor.contract.sync.SyncItemResult as WireResult
import kotlin.time.Instant

internal const val SYNC_SCHEMA_VERSION = 2

internal fun SyncPush.toRequest() = SyncPushRequest(
    schemaVersion = SYNC_SCHEMA_VERSION,
    pullCursor = pullCursor,
    categories = categories.map { change ->
        val item = change.value
        SyncCategoryChange(
            id = item.id,
            name = item.name,
            sigla = item.sigla,
            flow = item.flow.name,
            systemKey = item.systemKey,
            icon = item.icon,
            createdAt = item.createdAt.toEpochMilliseconds(),
            updatedAt = item.updatedAt.toEpochMilliseconds(),
            deletedAt = change.deletedAt?.toEpochMilliseconds(),
            baseVersion = change.baseVersion,
            generated = change.generated,
        )
    },
    tags = tags.map { change ->
        val item = change.value
        SyncTagChange(
            id = item.id,
            name = item.name,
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
            name = item.name,
            sigla = item.sigla,
            kind = item.kind.name,
            currency = item.currency,
            openingBalanceCents = item.openingBalanceCents,
            openingDate = item.openingDate.toString(),
            includeInTotal = item.includeInTotal,
            settleInstallmentsFrom = item.settleInstallmentsFrom?.toString(),
            institutionIspb = item.institutionIspb,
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
            description = item.description,
            accountId = item.accountId,
            categoryId = item.categoryId,
            tagIds = item.tagIds,
            excludedFromTotals = item.excludedFromTotals,
            amountCents = item.amountCents,
            currency = item.currency,
            installments = item.installments,
            startDate = item.startDate.toString(),
            endDate = item.endDate?.toString(),
            dayOfMonth = item.dayOfMonth,
            autoSettle = item.autoSettle,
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
            tagIds = item.tagIds,
            currency = item.currency,
            description = item.description,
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

internal fun WireResult.toDomain() = SyncItemResult(
    table = when (entity) {
        SyncEntity.CATEGORY -> SyncTable.CATEGORY
        SyncEntity.TAG -> SyncTable.TAG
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
            SyncIgnoredReason.UNKNOWN -> SyncIgnoreReason.OTHER
        }
    },
    problems = errors.map(FieldErrorDto::toDomain),
)

private fun FieldErrorDto.toDomain() = FieldProblem(field, code)

internal fun SyncPullResponse.toDomain() = SyncPage(
    categories = categories.map { it.toDomain() },
    tags = tags.map { it.toDomain() },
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
        flow = kindOf(CategoryFlow.entries, flow),
        systemKey = systemKey,
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
        icon = icon,
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
)

private fun SyncTagRecord.toDomain() = ServerRecord(
    value = Tag(id = id, name = name, createdAt = instant(createdAt), updatedAt = instant(updatedAt)),
    deletedAt = deletedAt?.let(::instant),
    version = version,
)

private fun SyncAccountRecord.toDomain() = ServerRecord(
    value = FinancialAccount(
        id = id,
        name = name,
        sigla = sigla,
        kind = kindOf(AccountKind.entries, kind),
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
)

private fun SyncSeriesRecord.toDomain() = ServerRecord(
    value = TransactionSeries(
        id = id,
        kind = kindOf(SeriesKind.entries, kind),
        description = description,
        accountId = accountId,
        categoryId = categoryId,
        tagIds = tagIds,
        excludedFromTotals = excludedFromTotals,
        amountCents = amountCents,
        currency = currency,
        installments = installments,
        startDate = date(startDate),
        endDate = endDate?.let(::date),
        dayOfMonth = dayOfMonth,
        autoSettle = autoSettle,
        createdAt = instant(createdAt),
        updatedAt = instant(updatedAt),
    ),
    deletedAt = deletedAt?.let(::instant),
    version = version,
)

private fun SyncTransactionRecord.toDomain() = ServerRecord(
    value = FinancialTransaction(
        id = id,
        type = kindOf(TransactionType.entries, type),
        amountCents = amountCents,
        date = date(date),
        settled = settled,
        accountId = accountId,
        counterAccountId = counterAccountId,
        counterAmountCents = counterAmountCents,
        categoryId = categoryId,
        tagIds = tagIds,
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
)

private fun <E : Enum<E>> kindOf(entries: List<E>, stored: String): E =
    entries.firstOrNull { it.name == stored } ?: throw SyncRemoteException.UpdateRequired()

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
