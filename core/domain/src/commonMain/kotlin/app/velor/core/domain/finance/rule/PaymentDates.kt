package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

/**
 * The payment date the app gives an installment on its own when it stops following the statement (the option is
 * turned off or the installment is taken off it): day 1 of its month. An installment paid this way no longer follows
 * its entry date (see [settledOnForEntry]).
 */
fun paymentDateAtMonthStart(date: LocalDate): LocalDate = date.yearMonth.firstDay

/**
 * The payment date the app gives an installment on its own when it moves to a statement that is already due: its own
 * date. An installment paid this way follows its entry date (see [settledOnForEntry]).
 */
fun paymentDateOnOwnDate(date: LocalDate): LocalDate = date
