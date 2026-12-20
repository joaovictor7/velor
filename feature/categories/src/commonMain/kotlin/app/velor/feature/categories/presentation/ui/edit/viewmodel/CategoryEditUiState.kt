package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryUsage
import app.velor.core.domain.finance.rule.resolveCategoryIcon
import app.velor.core.ui.util.FormStatus

internal data class CategoryForm(
    val name: String = "",
    val flow: CategoryFlow = CategoryFlow.EXPENSE,
    val icon: String? = null,
)

internal data class CategoryEditUiState(
    val loaded: Boolean = false,
    val notFound: Boolean = false,
    val loadFailed: Boolean = false,
    val isNew: Boolean = true,
    val isProtected: Boolean = false,
    val form: CategoryForm = CategoryForm(),
    val initialForm: CategoryForm = CategoryForm(),
    val flowLocked: Boolean = false,
    val systemKey: String? = null,
    val nameError: Boolean = false,
    val saveFailed: Boolean = false,
    val deleteUsage: CategoryUsage? = null,
    val busy: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val dirty get() = form != initialForm && !notFound

    val shownIcon get() = resolveCategoryIcon(form.icon, systemKey, form.name)

    val canDelete get() = !isNew && !isProtected

    val deleteConfirmVisible get() = deleteUsage != null
}
