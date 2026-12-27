package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.IntentReceiver
import kotlinx.datetime.YearMonth

internal interface LedgerIntentReceiver : IntentReceiver<LedgerIntentReceiver> {
    fun previousMonth()
    fun nextMonth()
    fun selectMonth(month: YearMonth)
    fun selectFilter(filter: StatementFilter)
    fun toggleSearch()
    fun setQuery(query: String)
    fun setFutureExpanded(expanded: Boolean)
    fun returnToToday()
    fun openEntry(id: String)
    fun selectEntry(id: String)
    fun closeEntry(id: String)
    fun payEntry(id: String)

    fun markEntryPending(id: String)
    fun scrollHandled(id: Int)
    fun retry()
    fun confirmOverduePayment(payment: OverduePayment)
    fun dismissOverduePayment()
}
