package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface AccountsIntent : Intent<AccountsIntentReceiver> {
    data object Retry : AccountsIntent {
        override fun execute(intentReceiver: AccountsIntentReceiver) = intentReceiver.retry()
    }

    data object NewAccount : AccountsIntent {
        override fun execute(intentReceiver: AccountsIntentReceiver) = intentReceiver.newAccount()
    }

    data class SetArchivedExpanded(private val expanded: Boolean) : AccountsIntent {
        override fun execute(intentReceiver: AccountsIntentReceiver) = intentReceiver.setArchivedExpanded(expanded)
    }

    data class OpenAccount(private val accountId: String) : AccountsIntent {
        override fun execute(intentReceiver: AccountsIntentReceiver) = intentReceiver.openAccount(accountId)
    }
}
