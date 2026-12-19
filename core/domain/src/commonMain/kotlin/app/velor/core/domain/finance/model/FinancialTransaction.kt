package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

data class FinancialTransaction(
    val id: String,
    val type: TransactionType,
    val amountCents: Long,
    val date: LocalDate,
    val settledOn: LocalDate? = null,
    val accountId: String,
    val counterAccountId: String? = null,
    val categoryId: String? = null,
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val description: String = "",
    val excludedFromTotals: Boolean = false,
    val seriesId: String? = null,
    val installmentNumber: Int? = null,
    val occurrenceMonth: YearMonth? = null,
    val autoSettle: Boolean = true,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isInstallment get() = installmentNumber != null

    /** Trims the description and checks the transaction invariants. */
    fun validated(): FinanceResult<FinancialTransaction> {
        val normalized = copy(description = description.trim())
        val error = normalized.firstError()
        return if (error == null) normalized.success() else error.failure()
    }

    private fun firstError(): FinanceError? = when {
        amountCents == 0L -> FinanceError.ZeroAmount
        !hasValidSign() -> FinanceError.InvalidAmountSign
        description.length > FinanceLimits.DESCRIPTION_MAX_LENGTH -> FinanceError.DescriptionTooLong
        !currency.isIsoCurrency() -> FinanceError.InvalidCurrency
        hasCategory() != requiresCategory() ->
            if (requiresCategory()) FinanceError.MissingCategory else FinanceError.UnexpectedCategory
        type == TransactionType.TRANSFER && counterAccountId == null -> FinanceError.MissingCounterAccount
        type != TransactionType.TRANSFER && counterAccountId != null -> FinanceError.UnexpectedCounterAccount
        counterAccountId == accountId -> FinanceError.SameAccount
        !hasValidSeriesLink() -> FinanceError.InvalidSeriesLink
        else -> null
    }

    private fun hasValidSign() = when (type) {
        TransactionType.EXPENSE, TransactionType.TRANSFER -> amountCents < 0
        TransactionType.INCOME -> amountCents > 0
        TransactionType.ADJUSTMENT -> true
    }

    private fun hasCategory() = categoryId != null

    private fun requiresCategory() = type == TransactionType.EXPENSE || type == TransactionType.INCOME

    private fun hasValidSeriesLink(): Boolean {
        if (installmentNumber == null && occurrenceMonth == null) return true
        return seriesId != null &&
            (installmentNumber == null || occurrenceMonth == null) &&
            (installmentNumber == null || type == TransactionType.EXPENSE) &&
            (installmentNumber == null || installmentNumber in 1..FinanceLimits.INSTALLMENTS_MAX)
    }
}
