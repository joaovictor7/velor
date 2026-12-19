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
)

internal fun Category.toItem() =
    CategoryItem(id = id, icon = displayIcon, name = name, flow = flow, isProtected = isProtected)

internal fun List<Category>.toSortedItems(): List<CategoryItem> =
    map { it.toItem() }.sortedWith(compareBy({ it.isProtected }, { it.name.lowercase() }))
