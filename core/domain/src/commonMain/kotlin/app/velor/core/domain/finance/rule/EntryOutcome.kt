package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

enum class EntryState { PAID, ON_STATEMENT, PENDING, OVERDUE }

enum class EntryDue { OVERDUE, STATEMENT, TODAY, UPCOMING }

data class EntryOutcome(
    val state: EntryState,
    val countsLater: Boolean,
    val due: EntryDue?,
    val dueToday: Boolean,
    val canPay: Boolean,
    val awaitedStatementDate: LocalDate? = null,
)

fun Ledger.outcomeOf(transaction: FinancialTransaction, shownMonth: YearMonth = today.yearMonth): EntryOutcome {
    val countsLater = transaction.onNextStatement && shownMonth < transaction.countingMonth
    val status = status(transaction)
    val overdue = status == TransactionStatus.PENDING && isOverdue(transaction)
    val state = when (status) {
        TransactionStatus.SETTLED -> EntryState.PAID
        TransactionStatus.ON_STATEMENT -> EntryState.ON_STATEMENT
        TransactionStatus.PENDING -> if (overdue && !countsLater) EntryState.OVERDUE else EntryState.PENDING
    }
    val dueToday = status == TransactionStatus.PENDING && isDueToday(transaction)
    return EntryOutcome(
        state = state,
        countsLater = countsLater,
        due = when {
            status != TransactionStatus.PENDING -> null
            overdue -> EntryDue.OVERDUE
            transaction.onNextStatement || awaitsStatement(transaction) -> EntryDue.STATEMENT
            dueToday -> EntryDue.TODAY
            else -> EntryDue.UPCOMING
        },
        dueToday = dueToday && state == EntryState.PENDING,
        canPay = status == TransactionStatus.PENDING && transaction.type != TransactionType.ADJUSTMENT,
        awaitedStatementDate = statementDate(transaction).takeIf { awaitsStatement(transaction) },
    )
}
