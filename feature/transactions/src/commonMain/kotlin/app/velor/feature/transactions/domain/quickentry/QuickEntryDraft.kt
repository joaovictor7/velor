package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate

enum class QuickEntryOrigin { WRITTEN, HISTORY, KEYWORD, DEFAULT }

data class QuickEntryField<out T>(
    val value: T,
    val origin: QuickEntryOrigin,
    val ranges: List<IntRange> = emptyList(),
) {
    override fun toString() = "QuickEntryField"
}

enum class QuickEntryAccountRole { UNMARKED, ORIGIN, DESTINATION }

data class QuickEntryHints(
    val amountKnown: Boolean = false,
    val ignoredNumbers: Set<String> = emptySet(),
) {
    override fun toString() = "QuickEntryHints"
}

enum class QuickInstallmentMode { TOTAL, PER_INSTALLMENT }

data class QuickEntryInstallments(val count: Int, val mode: QuickInstallmentMode)

enum class QuickEntryWarning {
    AmbiguousAmount,
    AmountTooLarge,
    InvalidInstallments,
    InstallmentsOnlyForExpense,
    InstallmentAmountTooSmall,
    InvalidDate,
    AmbiguousDate,
    AmbiguousAccount,
    TransferNeedsTwoAccounts,
    TransferDirectionUnclear,
    AmbiguousType,
    AmbiguousCategory,
    DescriptionTruncated,
    UnsupportedAmount,
    UnrecognizedDate,
    InstallmentsUnclear,
    InstallmentValueNotApplied,
    InstallmentValueUnclear,
}

data class QuickEntryDraft(
    val amountMagnitudeCents: QuickEntryField<Long>,
    val type: QuickEntryField<TransactionType>,
    val date: QuickEntryField<LocalDate>,
    val settled: Boolean,
    val installments: QuickEntryField<QuickEntryInstallments>?,
    val accountId: QuickEntryField<String>?,
    val counterAccountId: QuickEntryField<String>?,
    val categoryId: QuickEntryField<String>?,
    val description: QuickEntryField<String>?,
    val warnings: List<QuickEntryWarning>,
    val accountRole: QuickEntryAccountRole = QuickEntryAccountRole.UNMARKED,
    val applicable: Boolean = true,
) {
    override fun toString() = "QuickEntryDraft"
}
