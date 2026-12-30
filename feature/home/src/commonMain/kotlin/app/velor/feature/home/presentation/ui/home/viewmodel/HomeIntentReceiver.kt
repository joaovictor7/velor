package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.IntentReceiver

internal interface HomeIntentReceiver : IntentReceiver<HomeIntentReceiver> {
    fun retry()
    fun entryAnimationShown()
    fun openSettings()
    fun openNotifications()
    fun notificationsExplained()
    fun setHideValues(hidden: Boolean)
    fun openDay(day: Int)
    fun openToResolve()
    fun openLedger()
    fun openEntry(id: String)
    fun payEntry(id: String)

    fun markEntryPending(id: String)
    fun openAccount(accountId: String)
    fun newAccount()
    fun openAccounts()
    fun launch()
    fun openInsights()
    fun confirmOverduePayment(payment: OverduePayment)
    fun dismissOverduePayment()
}
