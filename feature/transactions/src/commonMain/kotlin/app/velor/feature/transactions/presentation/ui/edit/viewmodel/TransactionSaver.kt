package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.usecase.AdjustmentEdit
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.feature.transactions.presentation.message.TransactionMessage

internal sealed interface SaveOutcome {
    data object Unchanged : SaveOutcome

    data object Ignored : SaveOutcome

    class Saved(val message: TransactionMessage, val undo: suspend () -> Unit) : SaveOutcome

    class Rejected(val error: FinanceError) : SaveOutcome
}

internal class TransactionSaver(
    private val transactionId: String?,
    private val saveTransaction: SaveTransactionUseCase,
    private val undoSave: UndoSaveTransactionUseCase,
    private val createSeries: CreateSeriesUseCase,
    private val undoCreateSeries: UndoCreateSeriesUseCase,
    private val editSeries: EditSeriesOccurrenceUseCase,
    private val convertToSeries: ConvertToSeriesUseCase,
    private val editAdjustment: EditBalanceAdjustmentUseCase,
    private val undoSeries: UndoSeriesChangeUseCase,
) {
    suspend fun save(
        state: TransactionEditUiState,
        draft: TransactionDraft,
        seriesDraft: SeriesDraft?,
        adjustment: AdjustmentEdit?,
    ): SaveOutcome {
        val seriesEdit = state.series
        return when {
            adjustment != null -> if (state.dirty) saveAdjustment(adjustment) else SaveOutcome.Unchanged
            seriesEdit != null -> saveOccurrenceEdit(state, seriesEdit)
            seriesDraft != null -> saveSeries(seriesDraft)
            transactionId != null && !state.dirty -> SaveOutcome.Unchanged
            else -> saveSingle(draft)
        }
    }

    private suspend fun saveSingle(draft: TransactionDraft): SaveOutcome =
        when (val result = saveTransaction(draft)) {
            is FinanceResult.Success -> SaveOutcome.Saved(TransactionMessage.Saved) { undoSave(result.value) }
            is FinanceResult.Failure -> SaveOutcome.Rejected(result.error)
        }

    private suspend fun saveOccurrenceEdit(state: TransactionEditUiState, info: SeriesEditInfo): SaveOutcome {
        val edit = state.form.toOccurrenceEdit(state.initialForm, info.scope)
        if (edit.isEmpty) return SaveOutcome.Unchanged
        val scope = info.seriesScope
        val target = transactionId ?: return SaveOutcome.Ignored
        return when (val result = editSeries(target, scope, edit)) {
            is FinanceResult.Success -> {
                val message = if (scope == SeriesScope.THIS_ONLY) {
                    TransactionMessage.Saved
                } else {
                    TransactionMessage.SeriesSaved
                }
                SaveOutcome.Saved(message) { undoSeries(result.value) }
            }
            is FinanceResult.Failure -> SaveOutcome.Rejected(result.error)
        }
    }

    private suspend fun saveAdjustment(edit: AdjustmentEdit): SaveOutcome =
        when (val result = editAdjustment(edit)) {
            is FinanceResult.Success -> SaveOutcome.Saved(TransactionMessage.Saved) { undoSave(result.value) }
            is FinanceResult.Failure -> SaveOutcome.Rejected(result.error)
        }

    private suspend fun saveSeries(draft: SeriesDraft): SaveOutcome {
        val saved = transactionId?.let { convertToSeries(it, draft) } ?: createSeries(draft)
        return when (val result = saved) {
            is FinanceResult.Success -> {
                val message = when (draft.kind) {
                    SeriesKind.INSTALLMENT -> TransactionMessage.InstallmentsSaved
                    SeriesKind.MONTHLY -> TransactionMessage.MonthlySaved
                    SeriesKind.YEARLY -> TransactionMessage.YearlySaved
                }
                SaveOutcome.Saved(message) { undoCreateSeries(result.value) }
            }
            is FinanceResult.Failure -> SaveOutcome.Rejected(result.error)
        }
    }
}
