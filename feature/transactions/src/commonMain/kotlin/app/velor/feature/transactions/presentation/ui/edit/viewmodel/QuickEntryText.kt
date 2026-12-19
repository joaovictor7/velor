package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
import app.velor.feature.transactions.domain.quickentry.QuickEntryContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class QuickEntryText(
    private val state: MutableStateFlow<TransactionEditUiState>,
    private val scope: CoroutineScope,
    private val interpret: InterpretQuickEntryUseCase,
    private val contextSource: GetQuickEntryContextUseCase,
    private val asyncTaskUtils: AsyncTaskUtils,
) {
    private var context: QuickEntryContext? = null
    private var contextJob: Job? = null

    private val enabled get() = state.value.quick.enabled

    fun touch(vararg fields: QuickField) {
        if (!enabled) return
        val alreadyTouched = state.value.quick.touched
        state.update { it.copy(quick = it.quick.touching(fields.toList())) }
        if (QuickField.Amount in fields && QuickField.Amount !in alreadyTouched) refresh()
    }

    fun onTextChanged(text: String) {
        if (!enabled) return
        if (text.isNotBlank() && contextJob == null) {
            contextJob = scope.launch {
                asyncTaskUtils.runFlowTask(flow = contextSource()) {
                    context = it
                    refresh()
                }
            }
        }
        refresh()
    }

    fun refresh() {
        if (!enabled) return
        val current = state.value
        val text = current.form.description
        val ready = context
        val draft = if (ready == null || text.isBlank()) null else interpret(text, ready, current.quick.hints())
        state.update { if (it.quick.draft == draft) it else it.copy(quick = it.quick.copy(draft = draft)) }
    }

    fun apply() {
        state.update { current ->
            val merge = current.quickPreview ?: return@update current
            current.copy(
                form = merge.form,
                picker = null,
                keypadVisible = false,
                amountError = false,
                categoryError = false,
                accountError = false,
                counterError = false,
                saveFailed = false,
                errorFocus = null,
                quick = current.quick.appliedWith(merge, current.form),
            )
        }
        refresh()
    }
}
