package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.ui.util.FormStatus
import kotlinx.datetime.LocalDate

internal enum class EntryStatus { Loading, Ready, NoAccounts, NotFound, NotEditable, Failed }

internal enum class EntryPicker { Category, Account, From, To }

internal data class AccountOption(val id: String, val name: String, val sigla: String, val archived: Boolean)

internal data class CategoryOption(val id: String, val name: String, val sigla: String, val flow: CategoryFlow)

internal data class EntryForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: AmountInput = AmountInput(),
    val description: String = "",
    val date: LocalDate? = null,
    val settled: Boolean = true,
    val accountId: String? = null,
    val counterAccountId: String? = null,
    val expenseCategoryId: String? = null,
    val incomeCategoryId: String? = null,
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

internal data class TransactionEditUiState(
    val status: EntryStatus = EntryStatus.Loading,
    val isNew: Boolean = true,
    val form: EntryForm = EntryForm(),
    val initialForm: EntryForm = EntryForm(),
    val today: LocalDate? = null,
    val accounts: List<AccountOption> = emptyList(),
    val categories: List<CategoryOption> = emptyList(),
    val picker: EntryPicker? = null,
    val datePickerVisible: Boolean = false,
    val keypadVisible: Boolean = true,
    val amountError: Boolean = false,
    val categoryError: Boolean = false,
    val saveFailed: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val saving get() = formStatus.saving

    val dirty get() = form.withoutPrefill() != initialForm.withoutPrefill()

    val selectableAccounts get() = accounts.filterNot { it.archived }

    val transferBlocked get() = form.type == TransactionType.TRANSFER && selectableAccounts.size < 2

    val categoriesOfFlow
        get() = categories.filter {
            it.flow == if (form.type == TransactionType.INCOME) CategoryFlow.INCOME else CategoryFlow.EXPENSE
        }

    val selectedCategory get() = categories.firstOrNull { it.id == form.categoryId }

    val canSettle get() = form.date?.let { date -> today?.let { canSettleEntry(date, it) } } ?: false

    fun account(id: String?) = accounts.firstOrNull { it.id == id }
}
