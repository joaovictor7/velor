package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.Intent

internal sealed interface HomeIntent : Intent<HomeIntentReceiver> {
    data object EntryAnimationShown : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.entryAnimationShown()
    }

    data object Retry : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.retry()
    }

    data object OpenSettings : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openSettings()
    }

    data object OpenNotifications : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openNotifications()
    }

    data object NotificationsExplained : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.notificationsExplained()
    }

    data class SetHideValues(private val hidden: Boolean) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.setHideValues(hidden)
    }

    data class OpenDay(private val day: Int) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openDay(day)
    }

    data object OpenToResolve : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openToResolve()
    }

    data object OpenLedger : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openLedger()
    }

    data class OpenEntry(private val id: String) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openEntry(id)
    }

    data class PayEntry(private val id: String) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.payEntry(id)
    }

    data class MarkEntryPending(private val id: String) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.markEntryPending(id)
    }

    data class OpenAccount(private val accountId: String) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openAccount(accountId)
    }

    data object NewAccount : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.newAccount()
    }

    data object OpenInsights : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openInsights()
    }

    data object OpenAccounts : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.openAccounts()
    }

    data object Launch : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.launch()
    }

    data class ConfirmOverduePayment(private val payment: OverduePayment) : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.confirmOverduePayment(payment)
    }

    data object DismissOverduePayment : HomeIntent {
        override fun execute(intentReceiver: HomeIntentReceiver) = intentReceiver.dismissOverduePayment()
    }
}
