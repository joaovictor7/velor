package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

enum class EntryState { PAID, ON_STATEMENT, PENDING, OVERDUE }

enum class EntryDue { OVERDUE, STATEMENT, TODAY, UPCOMING }

/**
 * What a transaction is for the lists and the detail. [state] is [EntryState.OVERDUE] only when it does not count
 * later; [countsLater] is a marked installment whose statement month is after the month a list shows. [due] is set
 * for the ones still to resolve. [canPayFromList] is what a list row offers; [canPayAhead] is the payment before the
 * date (an installment), offered by the detail and never by a list.
 */
data class EntryOutcome(
    val state: EntryState,
    val countsLater: Boolean,
    val due: EntryDue?,
    val dueToday: Boolean,
    val canPayFromList: Boolean,
    val canPayAhead: Boolean,
) {
    val canPay get() = canPayFromList || canPayAhead
}

/** The [EntryOutcome] of [transaction]; [shownMonth] is the month the list counts its entries in. */
fun Ledger.outcomeOf(transaction: FinancialTransaction, shownMonth: YearMonth = today.yearMonth): EntryOutcome {
    val countsLater = transaction.onNextStatement && shownMonth < transaction.countingMonth
    val status = status(transaction)
    val overdue = status == TransactionStatus.PENDING && isOverdue(transaction)
    val state = when (status) {
        TransactionStatus.SETTLED -> EntryState.PAID
        TransactionStatus.ON_STATEMENT -> EntryState.ON_STATEMENT
        TransactionStatus.PENDING -> if (overdue && !countsLater) EntryState.OVERDUE else EntryState.PENDING
    }
    val payableNow = state == EntryState.OVERDUE || (state == EntryState.PENDING && !countsLater)
    val dueToday = status == TransactionStatus.PENDING && isDueToday(transaction)
    return EntryOutcome(
        state = state,
        countsLater = countsLater,
        due = when {
            status != TransactionStatus.PENDING -> null
            overdue -> EntryDue.OVERDUE
            transaction.onNextStatement -> EntryDue.STATEMENT
            dueToday -> EntryDue.TODAY
            else -> EntryDue.UPCOMING
        },
        dueToday = dueToday && state == EntryState.PENDING,
        canPayFromList = payableNow && transaction.type != TransactionType.ADJUSTMENT &&
            canSettleEntry(transaction.date, today) &&
            (!transaction.onNextStatement || today.yearMonth >= transaction.countingMonth),
        canPayAhead = state == EntryState.PENDING && canSettleEntry(transaction.date, today, transaction.isInstallment),
    )
}
