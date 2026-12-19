package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.CategoryFlow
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
    val saveFailed: Boolean = false,
    val deleteAffected: Int? = null,
    val busy: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val dirty get() = form != initialForm

    val canDelete get() = !isNew && !isProtected

    val deleteConfirmVisible get() = deleteAffected != null
}
