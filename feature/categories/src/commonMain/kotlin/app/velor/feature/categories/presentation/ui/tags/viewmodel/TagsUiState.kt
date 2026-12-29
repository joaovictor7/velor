package app.velor.feature.categories.presentation.ui.tags.viewmodel

import app.velor.core.domain.finance.model.Tag

internal enum class TagsStatus { Loading, Ready, Error }

internal data class TagItem(val id: String, val name: String, val unsent: Boolean = false)

internal data class TagsUiState(
    val status: TagsStatus = TagsStatus.Loading,
    val tags: List<TagItem> = emptyList(),
) {
    fun setLoading() = copy(status = TagsStatus.Loading)

    fun setError() = copy(status = TagsStatus.Error)

    fun setTags(list: List<Tag>, unsentIds: Set<String>) =
        copy(status = TagsStatus.Ready, tags = list.map { TagItem(it.id, it.name, it.id in unsentIds) })
}
