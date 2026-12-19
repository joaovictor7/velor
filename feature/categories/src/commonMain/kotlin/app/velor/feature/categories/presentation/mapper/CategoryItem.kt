package app.velor.feature.categories.presentation.mapper

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow

internal data class CategoryItem(
    val id: String,
    val sigla: String,
    val name: String,
    val flow: CategoryFlow,
    val isProtected: Boolean,
)

internal fun Category.toItem() =
    CategoryItem(id = id, sigla = sigla, name = name, flow = flow, isProtected = isProtected)

internal fun List<Category>.toSortedItems(): List<CategoryItem> =
    map { it.toItem() }.sortedWith(compareBy({ it.isProtected }, { it.name.lowercase() }))
