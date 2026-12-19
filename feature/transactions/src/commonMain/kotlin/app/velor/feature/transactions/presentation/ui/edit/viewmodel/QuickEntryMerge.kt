package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.feature.transactions.domain.quickentry.QuickEntryDraft
import app.velor.feature.transactions.domain.quickentry.QuickEntryOrigin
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

internal class QuickEntryMerge(val form: EntryForm, val pieces: List<QuickPiece>) {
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

    var result = form
    val typeApplied = writable(QuickField.Type, draft.type.origin)
    if (typeApplied) result = result.withType(draft.type.value, defaultCounter)
    val type = result.type

    val amountApplied = QuickField.Amount !in quick.touched
    if (amountApplied) result = result.copy(amount = AmountInput.of(draft.amountMagnitudeCents.value))

    val installments = draft.installments
    val installmentsApplied = installments != null && amountApplied && canRepeat &&
        type == TransactionType.EXPENSE && writable(QuickField.Installments, installments.origin)
    if (installments != null && installmentsApplied) {
        result = result.copy(
            repeat = EntryRepeat.Installments,
            installmentCount = installments.value.count.toString(),
            installmentMode = when (installments.value.mode) {
                QuickInstallmentMode.TOTAL -> InstallmentAmountMode.Total
                QuickInstallmentMode.PER_INSTALLMENT -> InstallmentAmountMode.PerInstallment
            },
        )
    }

    val dateApplied = writable(QuickField.Date, draft.date.origin)
    if (dateApplied) result = result.withDate(draft.date.value, today)

    val account = draft.accountId
    val accountApplied = account != null && writable(QuickField.Account, account.origin)
    if (account != null && accountApplied) result = result.copy(accountId = account.value)
    val counter = draft.counterAccountId
    val counterApplied = counter != null && type == TransactionType.TRANSFER &&
        writable(QuickField.Counter, counter.origin)
    if (counter != null && counterApplied) result = result.copy(counterAccountId = counter.value)
    if (type == TransactionType.TRANSFER && result.counterAccountId == result.accountId) {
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
    }

    val description = draft.description?.value
    result = result.copy(description = description.orEmpty())

    val pieces = buildList {
        if (amountApplied) {
            val each = installments?.takeIf {
                installmentsApplied && it.value.mode == QuickInstallmentMode.PER_INSTALLMENT
            }
            add(QuickPiece.Amount(draft.amountMagnitudeCents.value, each?.value?.count))
            if (installments != null && installmentsApplied && each == null) {
                add(QuickPiece.Installments(installments.value.count))
            }
        }
        if (description != null) add(QuickPiece.Description(description))
        if (category != null && categoryApplied) add(QuickPiece.Category(category.value))
        if (account != null && accountApplied) add(QuickPiece.Account(account.value, type == TransactionType.TRANSFER))
        if (counter != null && counterApplied) add(QuickPiece.Counter(counter.value))
        if (dateApplied) add(QuickPiece.Date(draft.date.value))
        if (typeApplied && type != TransactionType.EXPENSE) add(QuickPiece.Type(type))
    }
    return QuickEntryMerge(result, pieces)
}
