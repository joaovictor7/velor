package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import kotlinx.datetime.YearMonth
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.IntentReceiver

internal interface AccountDetailIntentReceiver : IntentReceiver<AccountDetailIntentReceiver> {
    fun edit()
    fun launch()
    fun transfer()
    fun openAdjust()
    fun dismissAdjust()
    fun setAdjustAmount(amount: AmountInput)
    fun openEntry(id: String)
    fun previousMonth()
    fun nextMonth()
    fun selectMonth(month: YearMonth)
    fun payEntry(id: String)

    fun markEntryPending(id: String)
    fun retry()
    fun confirmAdjust()
    fun toggleArchive()
    fun confirmOverduePayment(payment: OverduePayment)
    fun dismissOverduePayment()
}
