package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate

enum class QuickEntryOrigin { WRITTEN, HISTORY, KEYWORD, DEFAULT }

data class QuickEntryField<out T>(
    val value: T,
    val origin: QuickEntryOrigin,
    val ranges: List<IntRange> = emptyList(),
)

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
)
