package app.velor.feature.categories.presentation.ui.tagedit.viewmodel

import androidx.lifecycle.viewModelScope
import app.velor.core.analytic.event.CommonAnalyticEvent
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TagDraft
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.usecase.DeleteTagUseCase
import app.velor.core.domain.finance.usecase.GetTagUsageUseCase
import app.velor.core.domain.finance.usecase.RestoreTagUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.ui.base.BaseViewModel
import app.velor.core.ui.interfaces.UiState
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.TagEditScreenAnalytic
import app.velor.feature.categories.presentation.message.TagMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class TagEditViewModel(
    private val tagId: String?,
    private val analyticSender: AnalyticSender,
    private val tags: TagRepository,
    private val saveTag: SaveTagUseCase,
    private val deleteTag: DeleteTagUseCase,
    private val restoreTag: RestoreTagUseCase,
    private val tagUsage: GetTagUsageUseCase,
    private val messenger: Messenger<TagMessage>,
    ids: IdGenerator,
    private val asyncTaskUtils: AsyncTaskUtils,
) : BaseViewModel(), UiState<TagEditUiState>, TagEditIntentReceiver {

    override val intentReceiver = this

    private val _uiState = MutableStateFlow(TagEditUiState(isNew = tagId == null))
    override val uiState = _uiState.asStateFlow()

    private val formId = tagId ?: ids.newId()

    init {
        load()
    }

    override fun sendOpenScreenAnalytic() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask {
                analyticSender.sendEvent(CommonAnalyticEvent.OpenScreen(TagEditScreenAnalytic))
            }
        }
    }

    override fun setName(value: String) {
        val name = value.take(FinanceLimits.NAME_MAX_LENGTH)
        if (name == _uiState.value.name) return
        _uiState.update { it.copy(name = name, nameError = false, duplicateName = false, saveFailed = false) }
    }

    override fun save() {
        val state = _uiState.value
        if (!state.formStatus.canSave || !state.loaded || state.notFound || state.loadFailed) return
        if (state.busy) return
        _uiState.update {
            it.copy(formStatus = it.formStatus.startSaving(), saveFailed = false)
        }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(saveFailed = true) } },
                onCompletion = { _uiState.update { it.copy(formStatus = it.formStatus.finishSaving()) } },
            ) {
                val draft = TagDraft(id = formId, name = state.name, creating = tagId == null)
                when (val result = saveTag(draft)) {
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
        if (state.isNew || state.busy || state.formStatus.saving) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { messenger.show(TagMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                val usage = tagUsage(formId)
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
                onError = { messenger.show(TagMessage.Failed) },
                onCompletion = { _uiState.update { it.copy(busy = false) } },
            ) {
                if (deleteTag(formId)) {
                    messenger.show(TagMessage.Deleted) { restoreTag(formId) }
                    _uiState.update { it.copy(deleted = true, formStatus = it.formStatus.close()) }
                } else {
                    _uiState.update { it.copy(notFound = true) }
                }
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            asyncTaskUtils.runAsyncTask(
                onError = { _uiState.update { it.copy(loaded = true, loadFailed = true) } },
            ) {
                val stored = tagId?.let { tags.get(it) }
                _uiState.update {
                    when {
                        tagId == null -> it.copy(loaded = true)
                        stored == null -> it.copy(loaded = true, notFound = true)
                        else -> it.copy(loaded = true, name = stored.name, initialName = stored.name)
                    }
                }
            }
        }
    }

    private fun TagEditUiState.withError(error: FinanceError) = when (error) {
        FinanceError.InvalidName -> copy(nameError = true)
        FinanceError.DuplicateTagName -> copy(duplicateName = true)
        FinanceError.TagNotFound -> copy(notFound = true)
        else -> copy(saveFailed = true)
    }
}
