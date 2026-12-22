package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.IntentReceiver

internal interface AccountDetailIntentReceiver : IntentReceiver<AccountDetailIntentReceiver> {
    fun edit()
    fun launch()
    fun transfer()
    fun openAdjust()
    fun dismissAdjust()
    fun pressAdjustKey(key: AmountKey)
    fun openEntry(id: String)
    fun payEntry(id: String)

    fun markEntryPending(id: String)
    fun retry()
    fun confirmAdjust()
    fun toggleArchive()
    fun confirmOverduePayment(payment: OverduePayment)
    fun dismissOverduePayment()
}
