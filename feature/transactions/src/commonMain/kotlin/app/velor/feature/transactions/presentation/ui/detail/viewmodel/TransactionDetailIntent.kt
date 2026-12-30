package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.ui.interfaces.Intent

internal sealed interface TransactionDetailIntent : Intent<TransactionDetailIntentReceiver> {
    data class Show(private val transactionId: String, private val docked: Boolean) : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) =
            intentReceiver.show(transactionId, docked)
        override fun toString() = "Show"
    }

    data object TogglePaid : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.togglePaid()
    }

    data object ReturnToStatement : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.returnToStatement()
    }

    data object OpenSync : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.openSync()
    }

    data object Edit : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.edit()
    }

    data class OpenTag(private val tagId: String) : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.openTag(tagId)
    }

    data object Duplicate : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.duplicate()
    }

    data object Delete : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.delete()
    }

    data object StopRepeating : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.stopRepeating()
    }

    data class SelectScope(private val scope: SeriesScope) : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.selectScope(scope)
    }

    data object ConfirmDeleteAll : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.confirmDeleteAll()
    }

    data object DismissDeleteAll : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.dismissDeleteAll()
    }

    data object DismissSheet : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.dismissSheet()
    }

    data object Retry : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.retry()
    }

    data object CloseHandled : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) {
            intentReceiver.closeHandled()
        }
    }

    data class ConfirmOverduePayment(private val payment: OverduePayment) : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) =
            intentReceiver.confirmOverduePayment(payment)
    }

    data object DismissOverduePayment : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.dismissOverduePayment()
    }
}
