package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface AccountDetailIntentReceiver : IntentReceiver<AccountDetailIntentReceiver> {
    fun edit()
    fun openAdjust()
    fun dismissAdjust()
    fun setAdjustAmount(magnitudeCents: Long, negative: Boolean)
    fun confirmAdjust()
    fun toggleArchive()
    fun requestDelete()
    fun dismissDelete()
    fun confirmDelete()
}
