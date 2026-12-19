package app.velor.core.domain.finance.model

import kotlin.time.Instant

data class Category(
    val id: String,
    val name: String,
    val sigla: String,
    val flow: CategoryFlow,
    val systemKey: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isProtected
        get() = systemKey == DefaultCategory.OTHER_EXPENSE.key || systemKey == DefaultCategory.OTHER_INCOME.key

    /** Trims name and sigla, upper-cases the sigla and checks the category invariants. */
    fun validated(): FinanceResult<Category> {
        val normalized = copy(name = name.trim(), sigla = sigla.trim().uppercase())
        val error = when {
            normalized.name.isEmpty() || normalized.name.length > FinanceLimits.NAME_MAX_LENGTH ->
                FinanceError.InvalidName
            normalized.sigla.length != FinanceLimits.SIGLA_LENGTH -> FinanceError.InvalidSigla
            else -> null
        }
        return if (error == null) normalized.success() else error.failure()
    }
}
