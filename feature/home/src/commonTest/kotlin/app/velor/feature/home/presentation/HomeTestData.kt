package app.velor.feature.home.presentation

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal val TEST_NOW = Instant.fromEpochSeconds(1_700_000_000)
internal val TEST_TODAY = LocalDate(2026, 6, 15)

internal fun testAccount(
    id: String,
    name: String = "Conta $id",
    openingBalanceCents: Long = 0L,
    includeInTotal: Boolean = true,
    archived: Boolean = false,
    currency: String = "BRL",
) = FinancialAccount(
    id = id,
    name = name,
    sigla = "CA",
    kind = AccountKind.CHECKING,
    openingBalanceCents = openingBalanceCents,
    openingDate = LocalDate(2026, 1, 1),
    includeInTotal = includeInTotal,
    currency = currency,
    archivedAt = if (archived) TEST_NOW else null,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testTransaction(
    id: String,
    accountId: String = "a",
    amountCents: Long = -1_000L,
    date: LocalDate = TEST_TODAY,
    settled: Boolean = true,
    excludedFromTotals: Boolean = false,
    onNextStatement: Boolean = false,
    seriesId: String? = null,
    installmentNumber: Int? = null,
) = FinancialTransaction(
    id = id,
    type = if (amountCents > 0) TransactionType.INCOME else TransactionType.EXPENSE,
    amountCents = amountCents,
    date = date,
    settledOn = if (settled) date else null,
    accountId = accountId,
    categoryId = "c",
    excludedFromTotals = excludedFromTotals,
    seriesId = seriesId,
    installmentNumber = installmentNumber,
    onNextStatement = onNextStatement,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)
