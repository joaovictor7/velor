package app.velor.feature.login.presentation.ui.consent.viewmodel

import app.velor.core.domain.model.consent.ConsentDocument

internal data class ConsentDocumentRow(val document: ConsentDocument, val url: String?)

internal data class ConsentUiState(
    val initial: String = "",
    val isGoogle: Boolean = false,
    val name: String = "",
    val email: String = "",
    val documents: List<ConsentDocumentRow> = emptyList(),
    val isAccepting: Boolean = false,
    private val isLeaving: Boolean = false,
) {
    val isBusy get() = isAccepting || isLeaving

    fun setIdentity(initial: String, isGoogle: Boolean, name: String, email: String) =
        copy(initial = initial, isGoogle = isGoogle, name = name, email = email)

    fun setDocuments(documents: List<ConsentDocumentRow>) = copy(documents = documents)

    fun setAccepting(accepting: Boolean) = copy(isAccepting = accepting)

    fun setLeaving(leaving: Boolean) = copy(isLeaving = leaving)
}
