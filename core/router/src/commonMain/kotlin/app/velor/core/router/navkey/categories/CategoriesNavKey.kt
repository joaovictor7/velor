package app.velor.core.router.navkey.categories

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.navkey.OngoingWorkNavKey
import kotlinx.serialization.Serializable

@Serializable
data object CategoriesNavKey : NavKey

@Serializable
data class CategoryEditNavKey(
    val categoryId: String? = null,
    val incomeFlow: Boolean = false,
    val newCategoryId: String? = null,
) : OngoingWorkNavKey
