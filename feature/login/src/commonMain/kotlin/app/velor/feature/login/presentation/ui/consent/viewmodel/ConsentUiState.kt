package app.velor.feature.login.presentation.ui.consent.viewmodel

import app.velor.core.domain.model.consent.ConsentDocument

internal data class ConsentDocumentRow(val document: ConsentDocument, val url: String?)

internal data class ConsentUiState(
    val glyph: String = "",
    val name: String = "",
    val email: String = "",
    val documents: List<ConsentDocumentRow> = emptyList(),
    val isAccepting: Boolean = false,
    val isLeaving: Boolean = false,
) {
    val isBusy get() = isAccepting || isLeaving

    fun setIdentity(glyph: String, name: String, email: String) = copy(glyph = glyph, name = name, email = email)

    fun setDocuments(documents: List<ConsentDocumentRow>) = copy(documents = documents)

    fun setAccepting(accepting: Boolean) = copy(isAccepting = accepting)

    fun setLeaving(leaving: Boolean) = copy(isLeaving = leaving)
}
