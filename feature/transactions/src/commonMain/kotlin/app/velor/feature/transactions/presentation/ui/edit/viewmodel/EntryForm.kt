package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.canSettleEntry
import kotlinx.datetime.LocalDate

internal data class EntryForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: AmountInput = AmountInput(),
    val description: String = "",
    val date: LocalDate? = null,
    val settled: Boolean = true,
    val settledChoice: Boolean = true,
    val accountId: String? = null,
    val counterAccountId: String? = null,
    val expenseCategoryId: String? = null,
    val incomeCategoryId: String? = null,
    val excludedFromTotals: Boolean = false,
) {
    val categoryId
        get() = when (type) {
            TransactionType.EXPENSE -> expenseCategoryId
            TransactionType.INCOME -> incomeCategoryId
            else -> null
        }

    fun withoutPrefill() = copy(amount = AmountInput(amount.magnitudeCents))

    override fun toString() = "EntryForm"
}

internal fun EntryForm.toDraft(id: String, creating: Boolean, today: LocalDate): TransactionDraft? {
    val date = date ?: return null
    val accountId = accountId ?: return null
    return TransactionDraft(
        id = id,
        type = type,
        amountMagnitudeCents = amount.magnitudeCents,
        date = date,
        settled = settled && canSettleEntry(date, today),
        accountId = accountId,
        counterAccountId = counterAccountId,
        categoryId = categoryId,
        description = description,
        excludedFromTotals = excludedFromTotals,
        creating = creating,
    )
}
