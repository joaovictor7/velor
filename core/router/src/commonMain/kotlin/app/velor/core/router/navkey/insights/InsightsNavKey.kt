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
 * One category of the insights. [start] and [end] are "yyyy-MM-dd" (this month up to today when absent);
 * [accountIds] and [includePending] carry the filters of the list it was opened from, so the totals match the tapped
 * row. [openPeriod] names a period that ends today, which then follows the date instead of [start] and [end].
 */
@Serializable
data class CategoryInsightNavKey(
    val categoryId: String,
    val start: String? = null,
    val end: String? = null,
    val accountIds: List<String> = emptyList(),
    val includePending: Boolean = false,
    val openPeriod: String? = null,
) : NavKey
