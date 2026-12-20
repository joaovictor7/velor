package app.velor.feature.insights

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

internal fun testAccount(id: String, includeInTotal: Boolean = true, currency: String = "BRL") = FinancialAccount(
    id = id,
    name = "Conta $id",
    sigla = "CA",
    kind = AccountKind.CHECKING,
    openingBalanceCents = 0L,
    openingDate = LocalDate(2026, 1, 1),
    includeInTotal = includeInTotal,
    currency = currency,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testCategory(id: String, flow: CategoryFlow = CategoryFlow.EXPENSE) =
    Category(id, "Categoria $id", "CA", flow, null, TEST_NOW, TEST_NOW)

internal fun testExpense(
    id: String,
    cents: Long,
    categoryId: String = "food",
    date: LocalDate = TEST_TODAY,
    accountId: String = "a",
    settled: Boolean = true,
) = FinancialTransaction(
    id = id,
    type = TransactionType.EXPENSE,
    amountCents = -cents,
    date = date,
    settledOn = date.takeIf { settled },
    accountId = accountId,
    categoryId = categoryId,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)

internal fun testIncome(id: String, cents: Long, date: LocalDate = TEST_TODAY) = FinancialTransaction(
    id = id,
    type = TransactionType.INCOME,
    amountCents = cents,
    date = date,
    settledOn = date,
    accountId = "a",
    categoryId = "salary",
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)
