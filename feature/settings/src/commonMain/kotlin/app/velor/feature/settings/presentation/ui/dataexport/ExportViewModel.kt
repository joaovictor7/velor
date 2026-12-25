package app.velor.feature.settings.presentation.ui.dataexport

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.sync.SyncStatus
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.file.HandOffResult
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.settings.analytic.screen.ExportDataScreenAnalytic
import app.velor.feature.settings.presentation.model.hasWholeData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ExportViewModel(
    private val analyticSender: AnalyticSender,
    private val exportData: ExportFinanceDataUseCase,
    private val storage: FinanceStorage,
    private val syncStatus: Flow<SyncStatus>,
    private val runSync: suspend () -> Unit,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<ExportUiState>, ExportIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(initialState())
    override val uiState = _uiState.asStateFlow()

    private var generating: Job? = null

    init {
        dropWhenTheDatabaseChanges()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(ExportDataScreenAnalytic))
            }
        }
    }

    override fun generate() {
        val current = _uiState.value
        if (current.step == ExportStep.Preparing) return
        if (!_uiState.compareAndSet(current, initialState().copy(step = ExportStep.Preparing))) return
        generating = viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(onError = { _uiState.update { it.copy(step = ExportStep.Error) } }) {
                try {
                    if (!storage.keepsDataOnDevice && !syncStatus.hasWholeData(runSync)) {
                        _uiState.update { it.copy(step = ExportStep.Unavailable) }
                        return@runAsyncTask
                    }
                    when (val result = exportData()) {
                        is ExportResult.Ready -> _uiState.update { it.ready(result.data) }
                        is ExportResult.Failed -> _uiState.update {
                            it.copy(step = ExportStep.Failed, issues = result.issues, issueTotal = result.issueTotal)
                        }
                    }
                } catch (_: FinanceStorageUnavailableException) {
                    _uiState.update { it.copy(step = ExportStep.Unavailable) }
                }
            }
        }
    }

    override fun requestSave() = request(DeliveryRequest(DeliveryKind.Save))

    override fun requestShare() = request(DeliveryRequest(DeliveryKind.Share))

    override fun delivered(result: HandOffResult) {
        _uiState.update {
            val sharedFine = it.request?.kind == DeliveryKind.Share && result == HandOffResult.Done
            val shown = result.takeUnless { r -> r == HandOffResult.Cancelled || sharedFine }
            it.copy(request = null, lastDelivery = shown)
        }
    }

    private fun initialState() = ExportUiState(dataOnDevice = storage.keepsDataOnDevice)

    private fun request(request: DeliveryRequest) {
        _uiState.update {
            if (it.step == ExportStep.Ready && !it.delivering) it.copy(request = request, lastDelivery = null) else it
        }
    }

    private fun dropWhenTheDatabaseChanges() {
        viewModelScope.launch {
            val baseline = storage.generation.value
            storage.generation.collect { generation ->
                if (generation != baseline) {
                    generating?.cancel()
                    _uiState.value = initialState()
                }
            }
        }
    }
}
