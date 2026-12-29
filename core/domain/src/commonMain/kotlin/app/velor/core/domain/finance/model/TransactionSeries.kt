package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.time.Instant

data class TransactionSeries(
    val id: String,
    val kind: SeriesKind,
    val description: String = "",
    val accountId: String,
    val categoryId: String,
    val tagIds: List<String> = emptyList(),
    val excludedFromTotals: Boolean = false,
    val amountCents: Long,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val installments: Int? = null,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val dayOfMonth: Int = startDate.day,
    val autoSettle: Boolean = true,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val type get() = if (amountCents < 0) TransactionType.EXPENSE else TransactionType.INCOME

    val categoryFlow get() = if (amountCents < 0) CategoryFlow.EXPENSE else CategoryFlow.INCOME

    fun validated(): FinanceResult<TransactionSeries> {
        val normalized = copy(description = description.trim())
        val error = normalized.firstError()
        return if (error == null) normalized.success() else error.failure()
    }

    private fun firstError(): FinanceError? = when {
        amountCents == 0L -> FinanceError.ZeroAmount
        description.length > FinanceLimits.DESCRIPTION_MAX_LENGTH -> FinanceError.DescriptionTooLong
        !currency.isIsoCurrency() -> FinanceError.InvalidCurrency
        dayOfMonth !in 1..FinanceLimits.MAX_DAY_OF_MONTH -> FinanceError.InvalidDayOfMonth
        endDate != null && endDate < startDate -> FinanceError.EndBeforeStart
        tagIds.tagIdsError() != null -> tagIds.tagIdsError()
        kind == SeriesKind.INSTALLMENT -> installmentError()
        !autoSettle -> FinanceError.InvalidSeriesLink
        installments != null -> FinanceError.InvalidInstallmentCount
        else -> null
    }

    private fun installmentError(): FinanceError? = when {
        installments == null || installments !in FinanceLimits.INSTALLMENTS_MIN..FinanceLimits.INSTALLMENTS_MAX ->
            FinanceError.InvalidInstallmentCount
        amountCents > 0 -> FinanceError.InstallmentMustBeExpense
        abs(amountCents) < installments -> FinanceError.AmountTooSmallForInstallments
        else -> null
    }
}
