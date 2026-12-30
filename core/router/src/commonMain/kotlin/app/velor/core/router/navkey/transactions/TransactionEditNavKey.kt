package app.velor.core.router.navkey.transactions

import app.velor.core.router.navkey.OngoingWorkNavKey
import kotlinx.serialization.Serializable

@Serializable
enum class TransactionEntryKind { EXPENSE, INCOME, TRANSFER }

@Serializable
data class TransactionEditNavKey(
    val transactionId: String? = null,
    val duplicateOfId: String? = null,
    val accountId: String? = null,
    val kind: TransactionEntryKind? = null,
    val entryId: String? = null,
    val editsSeries: Boolean = false,
) : OngoingWorkNavKey
