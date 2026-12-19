package app.velor.core.router.navkey.transactions

import androidx.navigation3.runtime.NavKey
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class LedgerFilter { ALL, TO_RESOLVE, INCOME, EXPENSE }

/** The statement as the tab of the root navigation. */
@Serializable
data object LedgerTabNavKey : NavKey

/**
 * The statement opened from another screen. [month] is "yyyy-MM"; with [day] the list starts on that day (its month
 * is used when [month] is absent). Without both it starts on today.
 */
@Serializable
data class LedgerNavKey(
    val month: String? = null,
    val day: LocalDate? = null,
    val filter: LedgerFilter = LedgerFilter.ALL,
) : NavKey

@Serializable
data class TransactionDetailNavKey(val transactionId: String) : NavKey
