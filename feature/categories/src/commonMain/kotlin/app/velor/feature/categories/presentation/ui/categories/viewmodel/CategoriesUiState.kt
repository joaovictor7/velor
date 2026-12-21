package app.velor.feature.categories.presentation.ui.categories.viewmodel

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.feature.categories.presentation.mapper.CategoryItem
import app.velor.feature.categories.presentation.mapper.toSortedItems

internal enum class CategoriesStatus { Loading, Ready, Error }

internal data class CategoriesUiState(
    val status: CategoriesStatus = CategoriesStatus.Loading,
    val flow: CategoryFlow = CategoryFlow.EXPENSE,
    val categories: List<CategoryItem> = emptyList(),
) {
    val visible get() = categories.filter { it.flow == flow }

    fun setLoading() = copy(status = CategoriesStatus.Loading)

    fun setError() = copy(status = CategoriesStatus.Error)

    fun setCategories(list: List<Category>, unsentIds: Set<String> = emptySet()) =
        copy(status = CategoriesStatus.Ready, categories = list.toSortedItems(unsentIds))

    fun setFlow(flow: CategoryFlow) = copy(flow = flow)
}
