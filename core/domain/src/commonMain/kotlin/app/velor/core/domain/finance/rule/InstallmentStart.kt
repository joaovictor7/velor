package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

enum class FirstInstallmentOutcome { ON_STATEMENT, PAID, PAID_AHEAD, PENDING }

/**
 * How a new installment purchase starts, as the form shows it and as [planInstallmentStart] callers write it.
 * [offersStatementChoice] and [offersSettledChoice] say which switches apply; [onNextStatement] marks every installment
 * to count one month later; [canPayAhead] tells that the first one can be paid before its statement is due.
 */
data class InstallmentStart(
    val offersStatementChoice: Boolean,
    val onNextStatement: Boolean,
    val firstMonthHasNoStatement: Boolean,
    val outcome: FirstInstallmentOutcome,
    val canPayAhead: Boolean,
    val offersSettledChoice: Boolean,
) {
    val firstOnStatement get() = !onNextStatement
}

/**
 * The one rule for the first installment of a purchase dated [purchase], for an account that settles
 * installments from [settleFrom] and closes its statement on [closingDay]. [afterClosing] is the choice to count the
 * purchase in the next statement (null: what the closing day says); it only takes effect when that statement is valid
 * for the account. [settled] is the wish to create the first one paid. The form and the series creation both call it,
 * so what is shown is what is written.
 */
fun planInstallmentStart(
    purchase: LocalDate,
    settleFrom: LocalDate?,
    closingDay: Int?,
    today: LocalDate,
    afterClosing: Boolean?,
    settled: Boolean,
): InstallmentStart {
    val defaultOnStatement = firstInstallmentOnStatementByDefault(closingDay, purchase)
    val landsInOwnMonth = firstInstallmentLandsOnStatement(settleFrom, purchase, afterClosing = false)
    val landsNextMonth = firstInstallmentLandsOnStatement(settleFrom, purchase, afterClosing = true)
    val offersStatementChoice = landsInOwnMonth || (!defaultOnStatement && landsNextMonth)
    val onNextStatement = (afterClosing ?: !defaultOnStatement) && landsNextMonth
    val countingDate = if (onNextStatement) countingMonth(purchase, onNextStatement = true).firstDay else purchase
    val onStatement = settlesInstallmentOn(settleFrom, countingDate, today.yearMonth)
    val firstMonthHasNoStatement = offersStatementChoice && !onNextStatement && !landsInOwnMonth
    val canPayAhead = !onStatement && (purchase > today || (offersStatementChoice && onNextStatement))
    val outcome = when {
        onStatement -> FirstInstallmentOutcome.ON_STATEMENT
        settled -> if (canPayAhead) FirstInstallmentOutcome.PAID_AHEAD else FirstInstallmentOutcome.PAID
        else -> FirstInstallmentOutcome.PENDING
    }
    return InstallmentStart(
        offersStatementChoice = offersStatementChoice,
        onNextStatement = onNextStatement,
        firstMonthHasNoStatement = firstMonthHasNoStatement,
        outcome = outcome,
        canPayAhead = canPayAhead,
        offersSettledChoice = !onStatement && (!offersStatementChoice || firstMonthHasNoStatement || canPayAhead),
    )
}
