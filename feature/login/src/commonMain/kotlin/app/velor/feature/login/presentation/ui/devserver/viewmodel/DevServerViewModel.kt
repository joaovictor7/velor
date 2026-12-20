package app.velor.feature.login.presentation.ui.devserver.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.auth.usecase.InvalidateSessionUseCase
import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.model.bff.BffOverrideResult
import app.velor.core.domain.repository.BffEndpointRepository
import app.velor.core.domain.repository.BffHealthRepository
import app.velor.core.domain.util.BffBaseUrl
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.login.analytic.screen.DevServerScreenAnalytic
import app.velor.feature.login.presentation.base.LoginBaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class DevServerViewModel(
    analyticSender: AnalyticSender,
    private val bffEndpointRepository: BffEndpointRepository,
    private val bffHealthRepository: BffHealthRepository,
    private val invalidateSessionUseCase: InvalidateSessionUseCase,
    asyncTaskUtils: AsyncTaskUtils,
) : LoginBaseViewModel(analyticSender, DevServerScreenAnalytic, asyncTaskUtils),
    UiState<DevServerUiState>, DevServerIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(DevServerUiState())
    override val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch { asyncTaskUtils.runAsyncTask { loadCurrent() } }
    }

    override fun test(url: String) {
        runBusy {
            val candidate = url.trim().ifEmpty { null }
            _uiState.update { it.setResult(bffHealthRepository.check(candidate).toResult()) }
        }
    }

    override fun save(url: String) {
        runBusy {
            val target = BffBaseUrl.normalize(url)
            val changesHost = target != null && target != bffEndpointRepository.getBaseUrl()
            val result = when (bffEndpointRepository.setOverride(url)) {
                is BffOverrideResult.Saved -> DevServerResult.Saved
                is BffOverrideResult.InvalidUrl -> DevServerResult.InvalidUrl
                is BffOverrideResult.NotAllowed -> DevServerResult.NotAllowed
            }
            loadCurrent()
            _uiState.update { it.setResult(result) }
            if (result == DevServerResult.Saved && changesHost && bffEndpointRepository.isOverrideAllowed) {
                invalidateSessionUseCase()
            }
        }
    }

    override fun restoreDefault() {
        runBusy {
            val hadOverride = bffEndpointRepository.getOverride() != null
            bffEndpointRepository.clearOverride()
            loadCurrent()
            _uiState.update { it.setResult(DevServerResult.Restored) }
            if (hadOverride) invalidateSessionUseCase()
        }
    }

    private fun runBusy(task: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.setBusy(true).setResult(null) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.setResult(DevServerResult.Unreachable) } },
                onCompletion = { _uiState.update { it.setBusy(false) } },
            ) { task() }
        }
    }

    private suspend fun loadCurrent() {
        val url = bffEndpointRepository.getBaseUrl()
        val overridden = bffEndpointRepository.getOverride() != null
        _uiState.update { it.setCurrent(url, overridden) }
    }

    private fun BffHealthResult.toResult(): DevServerResult = when (this) {
        is BffHealthResult.Ok -> DevServerResult.Reachable
        is BffHealthResult.Unhealthy -> DevServerResult.Unhealthy(httpStatus)
        is BffHealthResult.Unreachable -> DevServerResult.Unreachable
        is BffHealthResult.InvalidUrl -> DevServerResult.InvalidUrl
        is BffHealthResult.NotConfigured -> DevServerResult.NotConfigured
    }
}
