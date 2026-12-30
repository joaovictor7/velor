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

fun Ledger.dueDate(transaction: FinancialTransaction): LocalDate = statementDate(transaction)
    ?: if (transaction.onNextStatement) transaction.countingMonth.lastDay else transaction.date

fun Ledger.isDueToday(transaction: FinancialTransaction): Boolean =
    !isSettled(transaction) && !awaitsStatement(transaction) && !transaction.onNextStatement &&
        transaction.date == today

fun Ledger.isOverdue(transaction: FinancialTransaction): Boolean =
    !isSettled(transaction) && dueDate(transaction) < today
