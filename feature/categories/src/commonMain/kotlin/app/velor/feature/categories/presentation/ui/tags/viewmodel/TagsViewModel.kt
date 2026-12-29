package app.velor.feature.categories.presentation.ui.tags.viewmodel

import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Tag
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.TagsScreenAnalytic
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class TagsViewModel(
    private val analyticSender: AnalyticSender,
    private val tags: Flow<List<Tag>>,
    private val unsentIds: Flow<Set<String>>,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TagsUiState>, UiEvent<TagsUiEvent>, TagsIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TagsUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<TagsUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(TagsScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun newTag() = navigate(TagEditNavKey())

    override fun openTag(tagId: String) = navigate(TagReportNavKey(tagId))

    private fun navigate(navKey: NavKey) {
        _uiEvent.emitEvent(TagsUiEvent.NavigateTo(NavigationModel(navKey)))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(tags, unsentIds) { list, unsent -> list to unsent },
                onError = { _uiState.update { it.setError() } },
            ) { [list, unsent] -> _uiState.update { it.setTags(list, unsent) } }
        }
    }
}
