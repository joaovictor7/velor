package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface AccountDetailIntent : Intent<AccountDetailIntentReceiver> {
    data object Edit : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.edit()
    }

    data object OpenAdjust : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.openAdjust()
    }

    data object DismissAdjust : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.dismissAdjust()
    }

    data class SetAdjustAmount(private val magnitudeCents: Long, private val negative: Boolean) :
        AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) =
            intentReceiver.setAdjustAmount(magnitudeCents, negative)
    }

    data object ConfirmAdjust : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.confirmAdjust()
    }

    data object ToggleArchive : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.toggleArchive()
    }

    data object RequestDelete : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.requestDelete()
    }

    data object DismissDelete : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.dismissDelete()
    }

    data object ConfirmDelete : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.confirmDelete()
    }
}
