package app.velor.core.router.navkey.transactions

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
enum class TransactionEntryKind { EXPENSE, INCOME, TRANSFER }

/**
 * Entry form for a simple transaction. Without arguments it creates one; [transactionId] edits it, [duplicateOfId]
 * starts a new one from another, and [accountId] and [kind] preselect the account and the type of a new one.
 * [entryId] is the id of the new entry and makes every opening a distinct screen.
 */
@Serializable
data class TransactionEditNavKey(
    val transactionId: String? = null,
    val duplicateOfId: String? = null,
    val accountId: String? = null,
    val kind: TransactionEntryKind? = null,
    val entryId: String? = null,
) : NavKey
