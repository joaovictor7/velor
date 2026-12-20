package app.velor.feature.transactions.presentation

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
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
    archived: Boolean = false,
    currency: String = "BRL",
) = FinancialAccount(
    id = id,
    name = name,
    sigla = "CA",
    currency = currency,
    kind = AccountKind.CHECKING,
    openingBalanceCents = 0L,
    openingDate = LocalDate(2026, 1, 1),
    archivedAt = if (archived) TEST_NOW else null,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testCategory(
    id: String,
    flow: CategoryFlow = CategoryFlow.EXPENSE,
    systemKey: String? = null,
) = Category(
    id = id,
    name = "Cat $id",
    sigla = "CT",
    flow = flow,
    systemKey = systemKey,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testTransaction(
    id: String,
    accountId: String = "a",
    categoryId: String? = "food",
    amountCents: Long = -1_000L,
    seriesId: String? = null,
    type: TransactionType = TransactionType.EXPENSE,
    counterAccountId: String? = null,
    date: LocalDate = TEST_TODAY,
    settledOn: LocalDate? = TEST_TODAY,
    excludedFromTotals: Boolean = false,
    currency: String = "BRL",
    counterAmountCents: Long? = null,
) = FinancialTransaction(
    id = id,
    type = type,
    amountCents = amountCents,
    date = date,
    settledOn = settledOn,
    accountId = accountId,
    counterAccountId = counterAccountId,
    counterAmountCents = counterAmountCents,
    currency = currency,
    excludedFromTotals = excludedFromTotals,
    categoryId = categoryId,
    description = "mercado",
    seriesId = seriesId,
    occurrenceMonth = seriesId?.let { kotlinx.datetime.YearMonth(2026, 6) },
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)
