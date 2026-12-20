package app.velor.feature.categories.presentation

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal val TEST_NOW = Instant.fromEpochSeconds(1_700_000_000)
internal val TEST_TODAY = LocalDate(2026, 6, 15)

internal fun testCategory(
    id: String,
    name: String = "Categoria $id",
    sigla: String = "CA",
    flow: CategoryFlow = CategoryFlow.EXPENSE,
    systemKey: String? = null,
    icon: String? = null,
) = Category(
    id = id,
    name = name,
    sigla = sigla,
    flow = flow,
    systemKey = systemKey,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
    icon = icon,
)

internal fun testTransaction(id: String, categoryId: String) = FinancialTransaction(
    id = id,
    type = TransactionType.EXPENSE,
    amountCents = -1_000L,
    date = TEST_TODAY,
    accountId = "acc",
    categoryId = categoryId,
    createdAt = TEST_NOW,
    updatedAt = TEST_NOW,
)
