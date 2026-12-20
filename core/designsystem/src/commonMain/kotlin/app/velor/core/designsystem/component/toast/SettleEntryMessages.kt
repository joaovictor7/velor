package app.velor.core.designsystem.component.toast

import app.velor.core.common.messaging.Messenger
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.ui.util.AsyncTaskUtils

class SettleMessages<M>(val paid: M, val received: M, val pending: M, val failed: M)

/**
 * Pays or unpays one list row through [SettleEntryUseCase] and tells the person with [messages]: the paid, received
 * and pending messages carry Undo, a failure is reported once, and a repeated or opposite tap held back by the use
 * case says nothing. Every list uses this, so the behavior is the same on all of them.
 */
suspend fun <M> SettleEntryUseCase.settleWithMessage(
    id: String,
    paid: Boolean,
    messenger: Messenger<M>,
    asyncTaskUtils: AsyncTaskUtils,
    messages: SettleMessages<M>,
) {
    asyncTaskUtils.runAsyncTask(onError = { messenger.show(messages.failed) }) {
        when (val outcome = invoke(id, paid)) {
            is SettleEntryUseCase.Outcome.Paid ->
                messenger.show(if (outcome.income) messages.received else messages.paid, undo = outcome.undo)
            is SettleEntryUseCase.Outcome.MarkedPending -> messenger.show(messages.pending, undo = outcome.undo)
            SettleEntryUseCase.Outcome.Failed -> messenger.show(messages.failed)
            SettleEntryUseCase.Outcome.InProgress, SettleEntryUseCase.Outcome.Unchanged -> Unit
        }
    }
}
