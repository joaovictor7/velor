package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.domain.quickentry.QuickEntryContext
import app.velor.feature.transactions.domain.quickentry.QuickSuggestion
import app.velor.feature.transactions.domain.quickentry.completeLastWord
import app.velor.feature.transactions.domain.quickentry.suggestQuickEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class QuickEntryText(
    private val state: MutableStateFlow<TransactionEditUiState>,
    private val scope: CoroutineScope,
    private val interpret: InterpretQuickEntryUseCase,
    private val contextSource: GetQuickEntryContextUseCase,
    private val asyncTaskUtils: AsyncTaskUtils,
    private val suggestionDispatcher: CoroutineDispatcher? = null,
) {
    private var context: QuickEntryContext? = null
    private var contextJob: Job? = null
    private var suggestionJob: Job? = null

    private val enabled get() = state.value.quick.enabled

    fun touch(vararg fields: QuickField) {
        if (!enabled) return
        state.update { it.copy(quick = it.quick.touching(fields.toList())) }
        if (QuickField.Amount in fields) refresh()
    }

    fun onTextChanged(text: String) {
        if (!enabled) return
        if (text.isNotBlank() && contextJob?.isActive != true) {
            contextJob = scope.launch {
                asyncTaskUtils.runFlowTask(flow = contextSource()) {
                    context = it
                    refresh()
                    refreshSuggestions()
                }
            }
        }
        refresh()
        refreshSuggestions()
    }

    fun applySuggestion(suggestion: QuickSuggestion): String =
        completeLastWord(state.value.form.description, suggestion)

    private fun refreshSuggestions() {
        suggestionJob?.cancel()
        val text = state.value.form.description
        val ready = context
        if (ready == null || text.isBlank()) {
            setSuggestions(text, emptyList())
            return
        }
        suggestionJob = scope.launch {
            val found = if (suggestionDispatcher == null) {
                suggestQuickEntry(text, ready)
            } else {
                withContext(suggestionDispatcher) { suggestQuickEntry(text, ready) }
            }
            setSuggestions(text, found)
        }
    }

    private fun setSuggestions(text: String, found: List<QuickSuggestion>) = state.update {
        if (it.form.description != text || it.quick.suggestions == found) {
            it
        } else {
            it.copy(quick = it.quick.copy(suggestions = found))
        }
    }

    fun refresh() {
        if (!enabled) return
        val current = state.value
        val text = current.form.description
        val ready = context
        val hints = current.quick.hints(current.form)
        val draft = if (ready == null || text.isBlank()) null else interpret(text, ready, hints)
        state.update { if (it.quick.draft == draft) it else it.copy(quick = it.quick.copy(draft = draft)) }
    }

    fun apply() {
        state.update { current ->
            val merge = current.quickPreview?.takeIf { it.applicable } ?: return@update current
            current.copy(
                form = merge.form,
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
                quick = current.quick.appliedWith(merge, current.form),
            ).withAccountChange(from = current, amountWritten = QuickField.Amount in merge.written)
                .withStatementChoiceKept(from = current)
                .withPaidAheadKept(from = current, tapped = false)
        }
        refresh()
    }
}
