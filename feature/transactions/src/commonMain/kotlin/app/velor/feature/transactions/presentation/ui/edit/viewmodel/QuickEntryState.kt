package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.feature.transactions.domain.quickentry.QuickEntryDraft

internal data class QuickEntryState(
    val enabled: Boolean = false,
    val draft: QuickEntryDraft? = null,
    val touched: Set<QuickField> = emptySet(),
    val seeded: Set<QuickField> = emptySet(),
    val appliedDescription: String? = null,
) {
    override fun toString() = "QuickEntryState"
}
