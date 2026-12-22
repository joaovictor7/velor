package app.velor.core.designsystem.component.toast

import app.velor.core.common.messaging.Messenger
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.ui.util.AsyncTaskUtils

class SettleMessages<M>(
    val paid: M,
    val received: M,
    val paidToday: M,
    val receivedToday: M,
    val pending: M,
    val failed: M,
)

/** This asked [LedgerEntry] as [entries] show it now, or null when it is gone or no longer overdue. */
fun LedgerEntry.stillOverdueIn(entries: List<LedgerEntry>): LedgerEntry? =
    entries.firstOrNull { it.id == id && it.status == LedgerEntryStatus.Overdue }

/**
 * Pays or unpays one list row through [SettleEntryUseCase] and tells the person with [messages]: the paid, received
 * and pending messages carry Undo, a failure is reported once, and a repeated or opposite tap held back by the use
 * case says nothing. A payment that moved the entry to today says so. [onPaymentDateRequired] is called for an
 * overdue entry paid without [overduePayment]. Every list uses this, so the behavior is the same on all of them.
 */
suspend fun <M> SettleEntryUseCase.settleWithMessage(
    id: String,
    paid: Boolean,
    messenger: Messenger<M>,
    asyncTaskUtils: AsyncTaskUtils,
    messages: SettleMessages<M>,
    overduePayment: OverduePayment? = null,
    onPaymentDateRequired: () -> Unit = {},
) {
    asyncTaskUtils.runAsyncTask(onError = { messenger.show(messages.failed) }) {
        when (val outcome = invoke(id, paid, overduePayment)) {
            is SettleEntryUseCase.Outcome.Paid -> {
                val message = if (outcome.movedToToday) {
                    if (outcome.income) messages.receivedToday else messages.paidToday
                } else {
                    if (outcome.income) messages.received else messages.paid
                }
                messenger.show(message, undo = outcome.undo)
            }
            SettleEntryUseCase.Outcome.PaymentDateRequired -> onPaymentDateRequired()
            is SettleEntryUseCase.Outcome.MarkedPending -> messenger.show(messages.pending, undo = outcome.undo)
            SettleEntryUseCase.Outcome.Failed -> messenger.show(messages.failed)
            SettleEntryUseCase.Outcome.InProgress, SettleEntryUseCase.Outcome.Unchanged -> Unit
        }
    }
}
