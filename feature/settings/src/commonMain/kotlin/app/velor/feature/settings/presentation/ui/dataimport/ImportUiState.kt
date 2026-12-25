package app.velor.feature.settings.presentation.ui.dataimport

import app.velor.core.domain.finance.exchange.ImportIssue
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.exchange.ImportPreview
import app.velor.core.domain.finance.exchange.ImportSummary
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase

internal sealed interface ImportStep {
    data object Choose : ImportStep

    data object Reading : ImportStep

    data class Ready(val fileName: String, val preview: ImportPreview, val failed: Boolean = false) : ImportStep

    data class NothingNew(val fileName: String, val summary: ImportSummary) : ImportStep

    data class Problems(val fileName: String, val issues: List<ImportIssue>, val total: Int) : ImportStep

    data class InvalidFile(val fileName: String, val reason: ImportIssueReason) : ImportStep

    data object TooLarge : ImportStep

    data object Unreadable : ImportStep

    data class Applying(val fileName: String) : ImportStep

    data class Sending(
        val fileName: String,
        val remaining: Int,
        val phase: SyncPhase,
        val failure: SyncFailure?,
    ) : ImportStep

    data class Done(val summary: ImportSummary, val changedSincePreview: Boolean, val refused: Int = 0) : ImportStep

    data object StorageChanged : ImportStep

    data object Unavailable : ImportStep

    data object Failed : ImportStep
}

internal data class ImportUiState(
    val step: ImportStep = ImportStep.Choose,
    val pickRequested: Boolean = false,
    val dataOnDevice: Boolean = true,
) {
    val busy get() = step is ImportStep.Reading || step is ImportStep.Applying || step is ImportStep.Sending
}
