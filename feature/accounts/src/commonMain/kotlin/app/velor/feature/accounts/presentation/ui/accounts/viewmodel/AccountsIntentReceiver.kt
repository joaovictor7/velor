package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface AccountsIntentReceiver : IntentReceiver<AccountsIntentReceiver> {
    fun retry()
    fun newAccount()
    fun openAccount(accountId: String)
    fun setArchivedExpanded(expanded: Boolean)
}
