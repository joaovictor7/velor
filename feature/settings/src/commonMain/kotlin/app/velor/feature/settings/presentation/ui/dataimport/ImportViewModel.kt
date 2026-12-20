package app.velor.feature.settings.presentation.ui.dataimport

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.exchange.ImportPreview
import app.velor.core.domain.finance.exchange.ImportResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.file.PickResult
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.ImportDataScreenAnalytic
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ImportViewModel(
    private val analyticSender: AnalyticSender,
    private val prepareImport: PrepareFinanceImportUseCase,
    private val applyImport: ApplyFinanceImportUseCase,
    private val storage: FinanceStorage,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<ImportUiState>, ImportIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(ImportUiState())
    override val uiState = _uiState.asStateFlow()

    private var working: Job? = null

    init {
        dropWhenTheDatabaseChanges()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(ImportDataScreenAnalytic))
            }
        }
    }

    override fun choose() {
        _uiState.update { if (it.busy || it.pickRequested) it else it.copy(pickRequested = true) }
    }

    override fun picked(result: PickResult) {
        val current = _uiState.value
        if (!current.pickRequested) return
        val released = current.copy(pickRequested = false)
        when (result) {
            PickResult.Cancelled -> _uiState.value = released
            PickResult.Unreadable -> _uiState.value = released.copy(step = ImportStep.Unreadable)
            is PickResult.TooLarge -> _uiState.value = released.copy(step = ImportStep.TooLarge)
            is PickResult.Picked -> read(released, result)
        }
    }

    override fun confirm() {
        val current = _uiState.value
        val ready = current.step as? ImportStep.Ready ?: return
        if (!_uiState.compareAndSet(current, current.copy(step = ImportStep.Applying(ready.fileName)))) return
        working = viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(step = ready.copy(failed = true)) } },
            ) {
                try {
                    val result = withContext(NonCancellable) { applyImport(ready.preview) }
                    _uiState.update { it.copy(step = apply(ready, result)) }
                } catch (_: FinanceStorageUnavailableException) {
                    _uiState.update { it.copy(step = ImportStep.Unavailable) }
                }
            }
        }
    }

    private fun read(released: ImportUiState, file: PickResult.Picked) {
        _uiState.value = released.copy(step = ImportStep.Reading)
        working = viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { _uiState.update { it.copy(step = ImportStep.Failed) } }) {
                try {
                    val preview = prepareImport(file.bytes)
                    _uiState.update { it.copy(step = stepOf(file.name, preview)) }
                } catch (_: FinanceStorageUnavailableException) {
                    _uiState.update { it.copy(step = ImportStep.Unavailable) }
                }
            }
        }
    }

    private fun stepOf(fileName: String, preview: ImportPreview): ImportStep = when {
        preview.hasIssues -> {
            val archive = preview.issues.firstOrNull { it.file == null && it.reason != ImportIssueReason.UnreadRecords }
            if (archive != null) {
                ImportStep.InvalidFile(fileName, archive.reason)
            } else {
                ImportStep.Problems(fileName, preview.issues, preview.issueTotal)
            }
        }
        !preview.canImport -> ImportStep.NothingNew(fileName, preview.summary)
        else -> ImportStep.Ready(fileName, preview)
    }

    private fun apply(ready: ImportStep.Ready, result: ImportResult): ImportStep = when (result) {
        is ImportResult.Imported -> ImportStep.Done(result.summary, result.changedSincePreview)
        is ImportResult.Rejected -> if (result.issues.any { it.reason == ImportIssueReason.StorageChanged }) {
            ImportStep.StorageChanged
        } else {
            ImportStep.Problems(ready.fileName, result.issues, result.issueTotal)
        }
    }

    private fun dropWhenTheDatabaseChanges() {
        viewModelScope.launch {
            val baseline = storage.generation.value
            storage.generation.collect { generation ->
                if (generation != baseline && _uiState.value.step !is ImportStep.Applying) {
                    working?.cancel()
                    _uiState.value = ImportUiState()
                }
            }
        }
    }
}
