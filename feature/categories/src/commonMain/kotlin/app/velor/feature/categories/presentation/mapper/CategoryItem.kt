package app.velor.feature.categories.presentation.mapper

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.CategoryIcon
import app.velor.core.domain.finance.rule.displayIcon

internal data class CategoryItem(
    val id: String,
    val icon: CategoryIcon,
    val name: String,
    val flow: CategoryFlow,
    val isProtected: Boolean,
    val unsent: Boolean = false,
)

internal fun Category.toItem(unsent: Boolean = false) =
    CategoryItem(id = id, icon = displayIcon, name = name, flow = flow, isProtected = isProtected, unsent = unsent)

internal fun List<Category>.toSortedItems(unsentIds: Set<String> = emptySet()): List<CategoryItem> =
    map { it.toItem(unsent = it.id in unsentIds) }.sortedWith(compareBy({ it.isProtected }, { it.name.lowercase() }))
