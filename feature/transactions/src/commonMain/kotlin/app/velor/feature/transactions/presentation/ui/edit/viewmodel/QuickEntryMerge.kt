package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.feature.transactions.domain.quickentry.QuickEntryAccountRole
import app.velor.feature.transactions.domain.quickentry.QuickEntryDraft
import app.velor.feature.transactions.domain.quickentry.QuickEntryOrigin
import app.velor.feature.transactions.domain.quickentry.QuickEntryWarning
import app.velor.feature.transactions.domain.quickentry.QuickInstallmentMode
import kotlinx.datetime.LocalDate

internal enum class QuickField { Amount, Type, Date, Account, Counter, Category, Installments }

internal sealed interface QuickPiece {
    data class Amount(val cents: Long, val installmentsEach: Int?) : QuickPiece {
        override fun toString() = "Amount"
    }

    data class Installments(val count: Int) : QuickPiece
    data class Description(val text: String) : QuickPiece {
        override fun toString() = "Description"
    }

    data class Category(val id: String) : QuickPiece
    data class Account(val id: String, val transfer: Boolean) : QuickPiece
    data class Counter(val id: String) : QuickPiece
    data class Date(val date: LocalDate) : QuickPiece
    data class Type(val type: TransactionType) : QuickPiece
}

internal class QuickEntryMerge(
    val form: EntryForm,
    val pieces: List<QuickPiece>,
    val written: Set<QuickField> = emptySet(),
    val warnings: List<QuickEntryWarning> = emptyList(),
    val applicable: Boolean = true,
) {
    override fun toString() = "QuickEntryMerge"
}

internal fun mergeQuickEntry(
    form: EntryForm,
    draft: QuickEntryDraft,
    quick: QuickEntryState,
    today: LocalDate,
    canRepeat: Boolean,
    categoryFlow: (String) -> CategoryFlow?,
    defaultCounter: (String?) -> String?,
): QuickEntryMerge {
    fun writable(field: QuickField, origin: QuickEntryOrigin) =
        field !in quick.touched && origin != QuickEntryOrigin.DEFAULT &&
            (origin == QuickEntryOrigin.WRITTEN || field !in quick.seeded)

    if (!draft.applicable) return QuickEntryMerge(form, emptyList(), warnings = draft.warnings, applicable = false)
    var result = quick.rebased(form, today, defaultCounter)
    val written = LinkedHashSet<QuickField>()
    val warnings = ArrayList<QuickEntryWarning>()

    val typeApplied = writable(QuickField.Type, draft.type.origin)
    if (typeApplied) {
        result = result.withType(draft.type.value, defaultCounter)
        written += QuickField.Type
    }
    val type = result.type
    val oneSided = typeApplied && type == TransactionType.TRANSFER &&
        (draft.accountId != null) != (draft.counterAccountId != null)
    if (oneSided && draft.accountId == null && QuickField.Account !in quick.touched) {
        result = result.copy(accountId = null)
    }
    if (typeApplied && type == TransactionType.TRANSFER && draft.counterAccountId == null &&
        QuickField.Counter !in quick.touched
    ) {
        result = result.copy(counterAccountId = null)
    }

    val installments = draft.installments
    val perInstallment = installments?.value?.mode == QuickInstallmentMode.PER_INSTALLMENT
    val amountFree = !quick.amountKnown(form)
    val installmentsAllowed = installments != null && canRepeat && type == TransactionType.EXPENSE &&
        writable(QuickField.Installments, installments.origin)
    val amountApplied = amountFree && (!perInstallment || installmentsAllowed)
    val installmentsApplied = installmentsAllowed && (!perInstallment || amountFree)
    if (perInstallment && !installmentsApplied) warnings += QuickEntryWarning.InstallmentValueNotApplied
    if (amountApplied) {
        result = result.copy(amount = AmountInput.of(draft.amountMagnitudeCents.value))
        written += QuickField.Amount
    }
    if (installments != null && installmentsApplied) {
        result = result.copy(
            repeat = EntryRepeat.Installments,
            installmentCount = installments.value.count.toString(),
            installmentMode = when (installments.value.mode) {
                QuickInstallmentMode.TOTAL -> InstallmentAmountMode.Total
                QuickInstallmentMode.PER_INSTALLMENT -> InstallmentAmountMode.PerInstallment
            },
        )
        written += QuickField.Installments
    }

    val dateApplied = writable(QuickField.Date, draft.date.origin)
    if (dateApplied) {
        result = result.withDate(draft.date.value, today)
        written += QuickField.Date
    }

    val account = draft.accountId
    val counter = draft.counterAccountId
    val loneOnTransfer = type == TransactionType.TRANSFER && account != null && counter == null &&
        draft.type.value != TransactionType.TRANSFER
    val loneDestination = loneOnTransfer && draft.accountRole == QuickEntryAccountRole.DESTINATION
    val accountApplied = account != null && writable(QuickField.Account, account.origin) &&
        (!loneOnTransfer || draft.accountRole == QuickEntryAccountRole.ORIGIN)
    if (account != null && accountApplied) {
        result = result.copy(accountId = account.value)
        written += QuickField.Account
    }
    val counterId = if (loneDestination) account?.value else counter?.value.takeIf { type == TransactionType.TRANSFER }
    val counterOrigin = if (loneDestination) account?.origin else counter?.origin
    val counterApplied = counterId != null && counterOrigin != null && counterId != result.accountId &&
        writable(QuickField.Counter, counterOrigin)
    if (counterId != null && counterApplied) {
        result = result.copy(counterAccountId = counterId)
        written += QuickField.Counter
    }
    if (type == TransactionType.TRANSFER && result.accountId != null && result.counterAccountId == result.accountId) {
        result = result.copy(counterAccountId = defaultCounter(result.accountId))
    }

    val category = draft.categoryId
    val categoryApplied = category != null && categoryFlow(category.value) == type.entryCategoryFlow() &&
        writable(QuickField.Category, category.origin)
    if (category != null && categoryApplied) {
        result = if (type == TransactionType.INCOME) {
            result.copy(incomeCategoryId = category.value)
        } else {
            result.copy(expenseCategoryId = category.value)
        }
        written += QuickField.Category
    }

    val description = draft.description?.value
    result = result.copy(description = description.orEmpty())

    val pieces = buildList {
        if (amountApplied) {
            val each = installments?.takeIf { installmentsApplied && perInstallment }
            add(QuickPiece.Amount(draft.amountMagnitudeCents.value, each?.value?.count))
        }
        if (installments != null && installmentsApplied && !perInstallment) {
            add(QuickPiece.Installments(installments.value.count))
        }
        if (description != null) add(QuickPiece.Description(description))
        if (category != null && categoryApplied) add(QuickPiece.Category(category.value))
        if (account != null && accountApplied) add(QuickPiece.Account(account.value, type == TransactionType.TRANSFER))
        if (counterId != null && counterApplied) add(QuickPiece.Counter(counterId))
        if (dateApplied) add(QuickPiece.Date(draft.date.value))
        add(QuickPiece.Type(type))
    }
    return QuickEntryMerge(result, pieces, written, warnings)
}
