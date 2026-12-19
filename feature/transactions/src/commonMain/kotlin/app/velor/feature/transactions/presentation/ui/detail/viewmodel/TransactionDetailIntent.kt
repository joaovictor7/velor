package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.ui.interfaces.Intent

internal sealed interface TransactionDetailIntent : Intent<TransactionDetailIntentReceiver> {
    data object TogglePaid : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.togglePaid()
    }

    data object Edit : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.edit()
    }

    data object Duplicate : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.duplicate()
    }

    data object Delete : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.delete()
    }

    data object Retry : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) = intentReceiver.retry()
    }

    data object CloseHandled : TransactionDetailIntent {
        override fun execute(intentReceiver: TransactionDetailIntentReceiver) {
            intentReceiver.closeHandled()
        }
    }
}
