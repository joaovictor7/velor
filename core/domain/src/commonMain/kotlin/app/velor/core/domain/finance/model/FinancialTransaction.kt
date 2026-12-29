package app.velor.core.domain.finance.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

data class FinancialTransaction(
    val id: String,
    val type: TransactionType,
    val amountCents: Long,
    val date: LocalDate,
    /** Marked as paid; unlike `Ledger.isSettled`, it does not include an installment on the statement. */
    val settled: Boolean = false,
    val accountId: String,
    val counterAccountId: String? = null,
    val counterAmountCents: Long? = null,
    val categoryId: String? = null,
    val tagIds: List<String> = emptyList(),
    val currency: String = FinanceLimits.DEFAULT_CURRENCY,
    val description: String = "",
    val excludedFromTotals: Boolean = false,
    val seriesId: String? = null,
    val installmentNumber: Int? = null,
    val occurrenceMonth: YearMonth? = null,
    val autoSettle: Boolean = true,
    val onNextStatement: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isInstallment get() = installmentNumber != null

    val counterEffectCents get() = counterAmountCents ?: -amountCents

    // The generator stamps a new occurrence with the current time, which must not beat a real edit made elsewhere.
    val isNeverEditedOccurrence get() = occurrenceMonth != null && createdAt == updatedAt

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
        counterAmountCents != null && type != TransactionType.TRANSFER -> FinanceError.UnexpectedCounterAmount
        counterAmountCents != null && counterAmountCents <= 0L -> FinanceError.InvalidCounterAmount
        !hasValidSeriesLink() -> FinanceError.InvalidSeriesLink
        onNextStatement && installmentNumber == null -> FinanceError.NextStatementNotAllowed
        tagIds.isNotEmpty() && !requiresCategory() -> FinanceError.UnexpectedTags
        else -> tagIds.tagIdsError()
    }

    private fun hasValidSign() = when (type) {
        TransactionType.EXPENSE, TransactionType.TRANSFER -> amountCents < 0
        TransactionType.INCOME -> amountCents > 0
        TransactionType.ADJUSTMENT -> true
    }

    private fun hasCategory() = categoryId != null

    private fun requiresCategory() = type == TransactionType.EXPENSE || type == TransactionType.INCOME

    private fun hasValidSeriesLink(): Boolean {
        if (seriesId == null) return installmentNumber == null && occurrenceMonth == null
        if ((installmentNumber == null) == (occurrenceMonth == null)) return false
        return installmentNumber == null ||
            (type == TransactionType.EXPENSE && installmentNumber in 1..FinanceLimits.INSTALLMENTS_MAX)
    }
}
