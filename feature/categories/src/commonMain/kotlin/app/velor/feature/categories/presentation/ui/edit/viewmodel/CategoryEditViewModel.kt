package app.velor.feature.categories.presentation.ui.edit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.CategoryDraft
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.usecase.DeleteCategoryUseCase
import app.velor.core.domain.finance.usecase.GetCategoryUsageUseCase
import app.velor.core.domain.finance.usecase.SaveCategoryUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.CategoryEditScreenAnalytic
import app.velor.feature.categories.presentation.message.CategoryMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class CategoryEditViewModel(
    private val categoryId: String?,
    initialIncome: Boolean,
    newCategoryId: String? = null,
    private val analyticSender: AnalyticSender,
    private val categories: CategoryRepository,
    private val saveCategory: SaveCategoryUseCase,
    private val deleteCategory: DeleteCategoryUseCase,
    private val categoryUsage: GetCategoryUsageUseCase,
    private val messenger: Messenger<CategoryMessage>,
    private val clock: FinanceClock,
    ids: IdGenerator,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<CategoryEditUiState>, CategoryEditIntentReceiver {

    override val intentReceiver = this

    private val newForm = CategoryForm(flow = if (initialIncome) CategoryFlow.INCOME else CategoryFlow.EXPENSE)
    private val _uiState = MutableStateFlow(
        CategoryEditUiState(isNew = categoryId == null, form = newForm, initialForm = newForm),
    )
    override val uiState = _uiState.asStateFlow()

    private val formId = categoryId ?: newCategoryId ?: ids.newId()

    init {
        load()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(CategoryEditScreenAnalytic))
            }
        }
    }

    override fun setName(value: String) {
        val name = value.take(FinanceLimits.NAME_MAX_LENGTH)
        if (name == _uiState.value.form.name) return
        updateForm { it.copy(name = name) }
        _uiState.update { it.copy(nameError = false, saveFailed = false) }
    }

    override fun setIcon(icon: CategoryIcon) {
        if (icon.key == _uiState.value.form.icon) return
        updateForm { it.copy(icon = icon.key) }
        _uiState.update { it.copy(saveFailed = false) }
    }

    override fun setFlow(flow: CategoryFlow) {
        if (_uiState.value.flowLocked) return
        updateForm { it.copy(flow = flow) }
    }

    override fun save() {
        val state = _uiState.value
        if (!state.formStatus.canSave || !state.loaded || state.notFound || state.loadFailed) return
        if (state.busy) return
        val form = state.form
        _uiState.update {
            it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false)
        }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                val draft = CategoryDraft(
                    id = formId,
                    name = form.name,
                    flow = form.flow,
                    icon = form.icon ?: state.shownIcon.key,
                    creating = categoryId == null,
                )
                when (val result = saveCategory(draft)) {
                    is FinanceResult.Success -> _uiState.update { it.copy(formStatus = it.formStatus.saveSucceeded()) }
                    is FinanceResult.Failure -> _uiState.update { it.withError(result.error) }
                }
            }
        }
    }

    override fun retry() {
        _uiState.update { it.copy(loaded = false, loadFailed = false) }
        load()
    }

    override fun requestClose() {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(formStatus = it.formStatus.requestClose(it.dirty)) }
    }

    override fun keepEditing() {
        _uiState.update { it.copy(formStatus = it.formStatus.keepEditing()) }
    }

    override fun discard() {
        _uiState.update { it.copy(formStatus = it.formStatus.discard()) }
    }

    override fun requestDelete() {
        val state = _uiState.value
        if (!state.canDelete || state.busy || state.formStatus.saving) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(CategoryMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                val usage = categoryUsage(formId)
                _uiState.update { it.copy(deleteUsage = usage) }
            }
        }
    }

    override fun dismissDelete() {
        _uiState.update { it.copy(deleteUsage = null) }
    }

    override fun confirmDelete() {
        if (_uiState.value.busy || _uiState.value.deleteUsage == null) return
        _uiState.update { it.copy(deleteUsage = null, busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(CategoryMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                if (deleteCategory(formId)) {
                    messenger.show(CategoryMessage.Deleted) { categories.restore(formId, clock.now()) }
                    _uiState.update { it.copy(formStatus = it.formStatus.close()) }
                } else {
                    messenger.show(CategoryMessage.DeleteBlocked)
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(loaded = true, loadFailed = true) } },
            ) {
                val stored = categoryId?.let { categories.get(it) }
                if (categoryId != null && stored == null) {
                    _uiState.update { it.copy(loaded = true, notFound = true) }
                    return@runAsyncTask
                }
                val form = stored?.let { CategoryForm(it.name, it.flow, it.icon) } ?: _uiState.value.form
                val locked = stored != null && (stored.isProtected || categoryUsage(stored.id).inUse)
                _uiState.update {
                    it.copy(
                        loaded = true,
                        isProtected = stored?.isProtected == true,
                        systemKey = stored?.systemKey,
                        form = form,
                        initialForm = if (stored != null) form else it.initialForm,
                        flowLocked = locked,
                    )
                }
            }
        }
    }

    private fun updateForm(transform: (CategoryForm) -> CategoryForm) {
        _uiState.update { it.copy(form = transform(it.form)) }
    }

    private fun CategoryEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.InvalidName -> copy(nameError = true)
        FinanceError.CategoryNotFound -> copy(notFound = true)
        FinanceError.FlowLocked -> copy(flowLocked = true, form = form.copy(flow = initialForm.flow))
        else -> copy(saveFailed = true)
    }
}
