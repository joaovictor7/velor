package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import kotlinx.datetime.YearMonth
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.usecase.OverduePayment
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

    data class SetAdjustAmount(private val amount: AmountInput) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.setAdjustAmount(amount)
        override fun toString() = "SetAdjustAmount"
    }

    data class OpenEntry(private val id: String) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.openEntry(id)
        override fun toString() = "OpenEntry"
    }

    data object PreviousMonth : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.previousMonth()
    }

    data object NextMonth : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.nextMonth()
    }

    data class SelectMonth(private val month: YearMonth) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.selectMonth(month)
        override fun toString() = "SelectMonth"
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

    data class ConfirmOverduePayment(private val payment: OverduePayment) : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) =
            intentReceiver.confirmOverduePayment(payment)
    }

    data object DismissOverduePayment : AccountDetailIntent {
        override fun execute(intentReceiver: AccountDetailIntentReceiver) = intentReceiver.dismissOverduePayment()
    }
}
