package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.IntentReceiver

internal interface TransactionDetailIntentReceiver : IntentReceiver<TransactionDetailIntentReceiver> {
    fun togglePaid()
    fun moveStatement(direction: StatementDirection)
    fun edit()
    fun openSync()
    fun duplicate()
    fun delete()
    fun stopRepeating()
    fun selectScope(scope: SeriesScope)
    fun dismissSheet()
    fun confirmDeleteAll()
    fun dismissDeleteAll()
    fun closeHandled()
    fun retry()
    fun confirmOverduePayment(payment: OverduePayment)
    fun dismissOverduePayment()
}
