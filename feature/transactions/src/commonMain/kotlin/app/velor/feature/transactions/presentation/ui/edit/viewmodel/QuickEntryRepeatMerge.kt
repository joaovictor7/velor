package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.designsystem.component.textfield.capitalizeFirst
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.onlyOtherAccountId
import app.velor.feature.transactions.domain.quickentry.RepeatableEntry

private fun EntryForm.entryContent(): List<Any?> {
    val transfer = type == TransactionType.TRANSFER
    return listOf(
        type,
        description.trim(),
        accountId,
        categoryId,
        counterAccountId.takeIf { transfer },
        amount.magnitudeCents,
        counterAmount.magnitudeCents.takeIf { transfer },
        settled,
        repeat,
    )
}

internal fun TransactionEditUiState.repeatChangesEntry(entry: RepeatableEntry) =
    withRepeat(entry).form.entryContent() != form.entryContent()

internal fun TransactionEditUiState.withRepeat(entry: RepeatableEntry): TransactionEditUiState {
    val transfer = entry.type == TransactionType.TRANSFER
    val usable = status == EntryStatus.Ready && quick.enabled && !saving && !formStatus.saved &&
        selectableAccounts.any { it.id == entry.accountId } &&
        (!transfer || selectableAccounts.any { it.id == entry.counterAccountId }) &&
        (transfer || categories.any { it.id == entry.categoryId })
    if (!usable) return this
    val description = entry.description.capitalizeFirst().take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
    val amountFree = form.amount.magnitudeCents == 0L
    val selectableIds = selectableAccounts.map { it.id }
    var next = form.withType(entry.type) { accountId -> onlyOtherAccountId(selectableIds, accountId) }
        .copy(accountId = entry.accountId, description = description)
    if (transfer) next = next.copy(counterAccountId = entry.counterAccountId)
    if (entry.type == TransactionType.EXPENSE) next = next.copy(expenseCategoryId = entry.categoryId)
    if (entry.type == TransactionType.INCOME) next = next.copy(incomeCategoryId = entry.categoryId)
    if (amountFree) {
        next = next.copy(
            amount = AmountInput.of(entry.amountCents),
            counterAmount = entry.counterAmountCents?.let { AmountInput.of(it) } ?: next.counterAmount,
        )
    }
    val touched = buildSet {
        add(QuickField.Type)
        add(QuickField.Account)
        add(if (transfer) QuickField.Counter else QuickField.Category)
        if (amountFree) add(QuickField.Amount)
    }
    return copy(
        form = next,
        picker = null,
        keypadVisible = false,
        counterTargeted = false,
        amountError = false,
        categoryError = false,
        accountError = false,
        counterError = false,
        counterAmountError = false,
        saveIssue = null,
        saveFailed = false,
        errorFocus = null,
        quick = quick.copy(
            repeats = emptyList(),
            repeatsHidden = true,
            appliedDescription = description,
            touched = quick.touched + touched,
        ),
    ).withAccountChange(from = this, amountWritten = amountFree)
        .withStatementChoiceKept(from = this)
        .withPaidAheadKept(from = this, tapped = false)
}
