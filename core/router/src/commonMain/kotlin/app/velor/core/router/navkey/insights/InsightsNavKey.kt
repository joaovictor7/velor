package app.velor.core.router.navkey.insights

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** The insights as the tab of the root navigation. */
@Serializable
data object InsightsTabNavKey : NavKey

/** The insights opened from another screen, with a way back. */
@Serializable
data object InsightsNavKey : NavKey

/**
 * One category of the insights. [month] is "yyyy-MM" (the current month when absent); [accountIds] and
 * [confirmedOnly] carry the filters of the list it was opened from, so the totals match the tapped row.
 */
@Serializable
data class CategoryInsightNavKey(
    val categoryId: String,
    val month: String? = null,
    val accountIds: List<String> = emptyList(),
    val confirmedOnly: Boolean = false,
) : NavKey
