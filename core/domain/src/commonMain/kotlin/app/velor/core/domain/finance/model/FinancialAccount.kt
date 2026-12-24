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
    val statementClosingDay: Int? = null,
    val institutionIspb: String? = null,
    val archivedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isArchived get() = archivedAt != null

    val countsInBalance get() = includeInTotal && !isArchived

    val countsInMonthFlow get() = includeInTotal

    /** Trims name and sigla, upper-cases the sigla and checks the account invariants. */
    fun validated(): FinanceResult<FinancialAccount> {
        val normalized = copy(
            name = name.trim(),
            sigla = sigla.normalizedSigla(),
            institutionIspb = institutionIspb?.trim()?.uppercase()?.ifEmpty { null },
        )
        val error = nameAndSiglaError(normalized.name, normalized.sigla)
            ?: when {
                !normalized.currency.isIsoCurrency() -> FinanceError.InvalidCurrency
                settleInstallmentsFrom != null && settleInstallmentsFrom.day != 1 -> FinanceError.InvalidSettleFrom
                statementClosingDay != null && statementClosingDay !in 1..FinanceLimits.MAX_DAY_OF_MONTH ->
                    FinanceError.InvalidStatementClosingDay
                (settleInstallmentsFrom == null) != (statementClosingDay == null) -> FinanceError.InvalidSettleFrom
                normalized.institutionIspb?.isIspb() == false -> FinanceError.InvalidInstitution
                else -> null
            }
        return if (error == null) normalized.success() else error.failure()
    }
}

internal fun String.isIspb() = length == ISPB_LENGTH && all { it in 'A'..'Z' || it in '0'..'9' }

private const val ISPB_LENGTH = 8

internal fun String.isIsoCurrency() = length == 3 && all { it in 'A'..'Z' }
