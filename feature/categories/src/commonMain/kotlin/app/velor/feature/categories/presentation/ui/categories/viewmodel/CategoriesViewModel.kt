package app.velor.feature.categories.presentation.ui.categories.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiEvent
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.CategoriesScreenAnalytic
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CategoriesViewModel(
    private val analyticSender: AnalyticSender,
    private val categories: CategoryRepository,
    private val unsentIds: Flow<Set<String>> = flowOf(emptySet()),
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<CategoriesUiState>, UiEvent<CategoriesUiEvent>, CategoriesIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(CategoriesUiState())
    override val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<CategoriesUiEvent>()
    override val uiEvent = _uiEvent.asSharedFlow()

    private var observeJob: Job? = null

    init {
        observe()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(CategoriesScreenAnalytic))
            }
        }
    }

    override fun retry() {
        _uiState.update { it.setLoading() }
        observe()
    }

    override fun selectFlow(flow: CategoryFlow) {
        _uiState.update { it.setFlow(flow) }
    }

    override fun newCategory() {
        val incomeFlow = _uiState.value.flow == CategoryFlow.INCOME
        _uiEvent.emitEvent(CategoriesUiEvent.NavigateTo(NavigationModel(CategoryEditNavKey(incomeFlow = incomeFlow))))
    }

    override fun openCategory(categoryId: String) {
        _uiEvent.emitEvent(CategoriesUiEvent.NavigateTo(NavigationModel(CategoryEditNavKey(categoryId))))
    }

    private fun observe() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            asyncTaskUtils.runFlowTask(
                flow = combine(categories.observeAll(), unsentIds) { list, unsent -> list to unsent },
                onError = { _uiState.update { it.setError() } },
            ) { (list, unsent) -> _uiState.update { it.setCategories(list, unsent) } }
        }
    }
}
