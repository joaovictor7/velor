package app.velor.core.router.navkey.transactions

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
enum class TransactionEntryKind { EXPENSE, INCOME, TRANSFER }

@Serializable
enum class SeriesEditScope { THIS_ONLY, THIS_AND_NEXT }

/**
 * Entry form for a simple transaction. Without arguments it creates one; [transactionId] edits it, [duplicateOfId]
 * starts a new simple one from another (a series member included), and [accountId] and [kind] preselect the account
 * and the type of a new one. [seriesScope] edits [transactionId], which belongs to a series, only this one or this
 * and the next ones. [entryId] is the id of the new entry and makes every opening a distinct screen.
 */
@Serializable
data class TransactionEditNavKey(
    val transactionId: String? = null,
    val duplicateOfId: String? = null,
    val accountId: String? = null,
    val kind: TransactionEntryKind? = null,
    val entryId: String? = null,
    val seriesScope: SeriesEditScope? = null,
) : NavKey
