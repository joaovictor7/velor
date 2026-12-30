package app.velor.core.router.navkey.accounts

import androidx.navigation3.runtime.NavKey
import app.velor.core.router.navkey.OngoingWorkNavKey
import kotlinx.serialization.Serializable

@Serializable
data object AccountsNavKey : NavKey

@Serializable
data class AccountDetailNavKey(val accountId: String) : NavKey

@Serializable
data class AccountEditNavKey(val accountId: String? = null, val newAccountId: String? = null) : OngoingWorkNavKey
