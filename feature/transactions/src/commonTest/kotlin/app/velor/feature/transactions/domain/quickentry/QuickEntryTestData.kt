package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal val QE_TODAY = LocalDate(2026, 6, 15)
internal val QE_FRIDAY = LocalDate(2026, 6, 19)
private val QE_NOW = Instant.fromEpochSeconds(1_700_000_000)

internal fun qeAccount(id: String, name: String, sigla: String, archived: Boolean = false) = FinancialAccount(
    id = id,
    name = name,
    sigla = sigla,
    kind = AccountKind.CHECKING,
    openingBalanceCents = 0L,
    openingDate = LocalDate(2026, 1, 1),
    archivedAt = if (archived) QE_NOW else null,
    createdAt = QE_NOW,
    updatedAt = QE_NOW,
)

internal fun qeCategory(id: String, name: String, flow: CategoryFlow, systemKey: String? = null) = Category(
    id = id,
    name = name,
    sigla = "CT",
    flow = flow,
    systemKey = systemKey,
    createdAt = QE_NOW,
    updatedAt = QE_NOW,
)

internal fun qeTransaction(
    id: String,
    description: String,
    categoryId: String?,
    accountId: String = "nu",
    type: TransactionType = TransactionType.EXPENSE,
    updatedAtSeconds: Long = 1_700_000_000,
) = FinancialTransaction(
    id = id,
    type = type,
    amountCents = if (type == TransactionType.INCOME) 1_000L else -1_000L,
    date = LocalDate(2026, 6, 1),
    accountId = accountId,
    categoryId = categoryId,
    description = description,
    createdAt = QE_NOW,
    updatedAt = Instant.fromEpochSeconds(updatedAtSeconds),
)

internal val QE_ACCOUNTS = listOf(
    qeAccount("nu", "Nubank", "NU"),
    qeAccount("in", "Inter", "IN"),
    qeAccount("bb", "Banco do Brasil", "BB"),
    qeAccount("po", "Poupança", "PO"),
    qeAccount("dn", "Dinheiro", "DE"),
    qeAccount("c6", "C6 Bank", "C6"),
    qeAccount("ar", "Arquivada", "AR", archived = true),
)

private val CATEGORY_NAMES = mapOf(
    DefaultCategory.PAYMENTS to "Pagamentos",
    DefaultCategory.HOUSING to "Moradia",
    DefaultCategory.CAR to "Carro",
    DefaultCategory.OTHER_EXPENSE to "Outros",
    DefaultCategory.GROCERIES to "Supermercado",
    DefaultCategory.SUBSCRIPTIONS to "Assinaturas",
    DefaultCategory.FOOD to "Alimentação",
    DefaultCategory.HEALTH to "Saúde",
    DefaultCategory.SALARY to "Salário",
    DefaultCategory.FREELANCE to "Freela",
    DefaultCategory.REIMBURSEMENT to "Reembolso",
    DefaultCategory.YIELDS to "Rendimentos",
    DefaultCategory.OTHER_INCOME to "Outros",
)

internal val QE_CATEGORIES = DefaultCategory.entries.map {
    qeCategory(it.key, CATEGORY_NAMES.getValue(it), it.flow, it.key)
} + qeCategory("pets", "Pets", CategoryFlow.EXPENSE)

internal fun qeContext(
    today: LocalDate = QE_TODAY,
    transactions: List<FinancialTransaction> = emptyList(),
    accounts: List<FinancialAccount> = QE_ACCOUNTS,
    categories: List<Category> = QE_CATEGORIES,
) = buildQuickEntryContext(today, accounts, categories, transactions)

private fun <T> QuickEntryField<T>?.show(hideDefault: Boolean = true): String {
    if (this == null) return "-"
    val mark = when (origin) {
        QuickEntryOrigin.WRITTEN -> "(w)"
        QuickEntryOrigin.HISTORY -> "(h)"
        QuickEntryOrigin.KEYWORD -> "(k)"
        QuickEntryOrigin.DEFAULT -> if (hideDefault) "" else "(d)"
    }
    return "$value$mark"
}

internal fun QuickEntryDraft?.summary(): String {
    if (this == null) return "none"
    val installmentsText = installments?.value?.let {
        "${it.count}${if (it.mode == QuickInstallmentMode.TOTAL) "T" else "P"}"
    } ?: "-"
    val warningText = if (warnings.isEmpty()) "-" else warnings.joinToString("+")
    return listOf(
        amountMagnitudeCents.value.toString(),
        type.show(),
        date.show(),
        if (settled) "paid" else "pending",
        "acc=${accountId.show()}",
        "cnt=${counterAccountId.show()}",
        "cat=${categoryId.show()}",
        "desc=${description.show()}",
        "inst=$installmentsText",
        "warn=$warningText",
    ).joinToString(" ")
}

internal fun interpretQuickEntry(text: String, context: QuickEntryContext = qeContext()) =
    InterpretQuickEntryUseCase()(text, context)
