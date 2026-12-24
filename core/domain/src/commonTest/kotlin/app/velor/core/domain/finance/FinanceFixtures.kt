package app.velor.core.domain.finance

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

internal val NOW = Instant.fromEpochSeconds(1_700_000_000)
internal val TODAY = LocalDate(2026, 6, 15)

internal class FakeIdGenerator : IdGenerator {
    private var counter = 0

    override fun newId() = "id-${++counter}"

    override fun categoryId(systemKey: String) = "category-$systemKey"

    override fun occurrenceId(seriesId: String, month: YearMonth) = "$seriesId@$month"
}

internal fun account(
    id: String = "a",
    openingBalanceCents: Long = 0L,
    includeInTotal: Boolean = true,
    settleInstallmentsFrom: LocalDate? = null,
    archived: Boolean = false,
    currency: String = "BRL",
    statementClosingDay: Int? = settleInstallmentsFrom?.let { 31 },
) = FinancialAccount(
    id = id,
    currency = currency,
    name = "Account $id",
    sigla = "AC",
    kind = AccountKind.CHECKING,
    openingBalanceCents = openingBalanceCents,
    openingDate = LocalDate(2026, 1, 1),
    includeInTotal = includeInTotal,
    settleInstallmentsFrom = settleInstallmentsFrom,
    statementClosingDay = statementClosingDay,
    archivedAt = if (archived) NOW else null,
    createdAt = NOW,
    updatedAt = NOW,
)

internal fun transaction(
    id: String,
    type: TransactionType = TransactionType.EXPENSE,
    amountCents: Long = -1_000L,
    date: LocalDate = TODAY,
    settled: Boolean = false,
    accountId: String = "a",
    counterAccountId: String? = null,
    counterAmountCents: Long? = null,
    categoryId: String? = if (type == TransactionType.EXPENSE || type == TransactionType.INCOME) "c" else null,
    excludedFromTotals: Boolean = false,
    seriesId: String? = null,
    installmentNumber: Int? = null,
    occurrenceMonth: YearMonth? = null,
    autoSettle: Boolean = true,
    onNextStatement: Boolean = false,
) = FinancialTransaction(
    id = id,
    type = type,
    amountCents = amountCents,
    date = date,
    settled = settled,
    accountId = accountId,
    counterAccountId = counterAccountId,
    counterAmountCents = counterAmountCents,
    categoryId = categoryId,
    excludedFromTotals = excludedFromTotals,
    seriesId = seriesId,
    installmentNumber = installmentNumber,
    occurrenceMonth = occurrenceMonth,
    autoSettle = autoSettle,
    onNextStatement = onNextStatement,
    createdAt = NOW,
    updatedAt = NOW,
)

internal fun series(
    id: String = "s",
    kind: SeriesKind = SeriesKind.MONTHLY,
    amountCents: Long = -10_000L,
    startDate: LocalDate = TODAY,
    endDate: LocalDate? = null,
    installments: Int? = null,
    dayOfMonth: Int = startDate.day,
    accountId: String = "a",
    description: String = "",
    currency: String = "BRL",
) = TransactionSeries(
    id = id,
    currency = currency,
    kind = kind,
    description = description,
    accountId = accountId,
    categoryId = "c",
    amountCents = amountCents,
    installments = installments,
    startDate = startDate,
    endDate = endDate,
    dayOfMonth = dayOfMonth,
    createdAt = NOW,
    updatedAt = NOW,
)
