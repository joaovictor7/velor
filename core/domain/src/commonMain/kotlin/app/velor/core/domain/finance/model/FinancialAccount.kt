package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate
import kotlin.time.Instant

data class FinancialAccount(
    val id: String,
    val name: String,
    val sigla: String,
    val kind: AccountKind,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val openingBalanceCents: Long,
    val openingDate: LocalDate,
    val includeInTotal: Boolean = true,
    val settleInstallmentsFrom: LocalDate? = null,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isArchived get() = archivedAt != null

    val countsInBalance get() = includeInTotal && !isArchived

    val countsInMonthFlow get() = includeInTotal

    /** Trims name and sigla, upper-cases the sigla and checks the account invariants. */
    fun validated(): FinanceResult<FinancialAccount> {
        val normalized = copy(name = name.trim(), sigla = sigla.trim().uppercase())
        val error = when {
            normalized.name.isEmpty() || normalized.name.length > FinanceLimits.NAME_MAX_LENGTH ->
                FinanceError.InvalidName
            normalized.sigla.length != FinanceLimits.SIGLA_LENGTH -> FinanceError.InvalidSigla
            !normalized.currency.isIsoCurrency() -> FinanceError.InvalidCurrency
            settleInstallmentsFrom != null && settleInstallmentsFrom.day != 1 -> FinanceError.InvalidSettleFrom
            else -> null
        }
        return if (error == null) normalized.success() else error.failure()
    }
}

internal fun String.isIsoCurrency() = length == 3 && all { it in 'A'..'Z' }
