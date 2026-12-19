package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryUsage
import app.velor.core.ui.util.FormStatus

internal data class CategoryForm(
    val name: String = "",
    val sigla: String = "",
    val flow: CategoryFlow = CategoryFlow.EXPENSE,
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
    val siglaOwner: String? = null,
    val nameError: Boolean = false,
    val siglaError: Boolean = false,
    val siglaDuplicate: Boolean = false,
    val saveFailed: Boolean = false,
    val deleteUsage: CategoryUsage? = null,
    val busy: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val dirty get() = form != initialForm && !notFound

    val canDelete get() = !isNew && !isProtected

    val deleteConfirmVisible get() = deleteUsage != null
}
