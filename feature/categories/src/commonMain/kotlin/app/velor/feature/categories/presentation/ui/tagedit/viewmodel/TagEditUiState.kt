package app.velor.feature.categories.presentation.ui.tagedit.viewmodel

import app.velor.core.ui.util.FormStatus

internal data class TagEditUiState(
    val loaded: Boolean = false,
    val notFound: Boolean = false,
    val loadFailed: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val initialName: String = "",
    val nameError: Boolean = false,
    val duplicateName: Boolean = false,
    val saveFailed: Boolean = false,
    val deleteUsage: Int? = null,
    val deleted: Boolean = false,
    val busy: Boolean = false,
    val formStatus: FormStatus = FormStatus(),
) {
    val dirty get() = name != initialName && !notFound
}
