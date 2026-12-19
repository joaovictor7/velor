package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.ui.interfaces.IntentReceiver

internal interface TransactionDetailIntentReceiver : IntentReceiver<TransactionDetailIntentReceiver> {
    fun togglePaid()
    fun edit()
    fun duplicate()
    fun delete()
    fun closeHandled()
    fun retry()
}
