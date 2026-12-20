package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.ui.interfaces.Intent

internal sealed interface AccountDetailIntent : Intent<AccountDetailIntentReceiver> {
    data object Edit : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.edit()
    }

    data object Launch : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.launch()
    }

    data object Transfer : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.transfer()
    }

    data object OpenAdjust : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.openAdjust()
    }

    data object DismissAdjust : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.dismissAdjust()
    }

    data class PressAdjustKey(private val key: AmountKey) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.pressAdjustKey(key)
        override fun toString() = "PressAdjustKey"
    }

    data class OpenEntry(private val id: String) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.openEntry(id)
        override fun toString() = "OpenEntry"
    }

    data class PayEntry(private val id: String) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.payEntry(id)
        override fun toString() = "PayEntry"
    }

    data class MarkEntryPending(private val id: String) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.markEntryPending(id)
        override fun toString() = "MarkEntryPending"
    }

    data object Retry : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.retry()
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
