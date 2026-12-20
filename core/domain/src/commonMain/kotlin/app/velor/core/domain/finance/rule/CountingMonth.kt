package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

/** The month a transaction dated [date] counts in: the month of the date, or the next one on the next statement. */
fun countingMonth(date: LocalDate, onNextStatement: Boolean): YearMonth =
    if (onNextStatement) date.yearMonth.plus(1, DateTimeUnit.MONTH) else date.yearMonth

/** [countingMonth] of this transaction: the one rule behind every sum by month. */
val FinancialTransaction.countingMonth: YearMonth get() = countingMonth(date, onNextStatement)

/** The day this transaction starts to count: its date, or the first day of its statement month when marked. */
val FinancialTransaction.countingDate: LocalDate get() = if (onNextStatement) countingMonth.firstDay else date

/** The day after which a pending transaction is overdue: its date, or the last day of the statement month. */
val FinancialTransaction.dueDate: LocalDate get() = if (onNextStatement) countingMonth.lastDay else date

/** Whether [transaction] is pending, not on the next statement, and dated today. */
fun Ledger.isDueToday(transaction: FinancialTransaction): Boolean =
    !isSettled(transaction) && !transaction.onNextStatement && transaction.date == today

/** Whether [transaction] is pending and past its [dueDate] as of today. */
fun Ledger.isOverdue(transaction: FinancialTransaction): Boolean =
    !isSettled(transaction) && transaction.dueDate < today
