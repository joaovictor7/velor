package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.Intent
import kotlinx.datetime.YearMonth

internal sealed interface LedgerIntent : Intent<LedgerIntentReceiver> {
    data object PreviousMonth : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.previousMonth()
    }

    data object NextMonth : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.nextMonth()
    }

    data class SelectMonth(private val month: YearMonth) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.selectMonth(month)
    }

    data class SelectFilter(private val filter: StatementFilter) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.selectFilter(filter)
    }

    data object ToggleSearch : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.toggleSearch()
    }

    data class SetQuery(private val query: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.setQuery(query)
        override fun toString() = "SetQuery"
    }

    data class SetFutureExpanded(private val expanded: Boolean) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.setFutureExpanded(expanded)
    }

    data object ReturnToToday : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.returnToToday()
    }

    data class OpenEntry(private val id: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.openEntry(id)
        override fun toString() = "OpenEntry"
    }

    data class PayEntry(private val id: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.payEntry(id)
        override fun toString() = "PayEntry"
    }

    data class MarkEntryPending(private val id: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.markEntryPending(id)
        override fun toString() = "MarkEntryPending"
    }

    data class SelectEntry(private val id: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.selectEntry(id)
        override fun toString() = "SelectEntry"
    }

    data class CloseEntry(private val id: String) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.closeEntry(id)
        override fun toString() = "CloseEntry"
    }

    data class ScrollHandled(private val id: Int) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) {
            intentReceiver.scrollHandled(id)
        }

        override fun toString() = "ScrollHandled"
    }

    data object Retry : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.retry()
    }

    data class ConfirmOverduePayment(private val payment: OverduePayment) : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.confirmOverduePayment(payment)

        override fun toString() = "ConfirmOverduePayment"
    }

    data object DismissOverduePayment : LedgerIntent {
        override fun execute(intentReceiver: LedgerIntentReceiver) = intentReceiver.dismissOverduePayment()
    }
}
