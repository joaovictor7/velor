package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate

enum class FirstInstallmentOutcome { ON_STATEMENT, PAID, PAID_AHEAD, PENDING }

data class InstallmentStart(
    val hasStatement: Boolean,
    val offersStatementChoice: Boolean,
    val paidByHand: Boolean,
    val onNextStatement: Boolean,
    val firstMonthHasNoStatement: Boolean,
    val outcome: FirstInstallmentOutcome,
    val canPayAhead: Boolean,
    val offersSettledChoice: Boolean,
) {
    val firstOnStatement get() = !onNextStatement
}

fun planInstallmentStart(
    purchase: LocalDate,
    settleFrom: LocalDate?,
    closingDay: Int?,
    today: LocalDate,
    afterClosing: Boolean?,
    settled: Boolean,
    autoSettle: Boolean,
): InstallmentStart {
    val defaultOnStatement = closingDay == null || purchaseEntersStatementOfItsMonth(closingDay, purchase)
    val statementStart = settleFrom.takeIf { closingDay != null }
    val landsInOwnMonth = firstInstallmentLandsOnStatement(statementStart, purchase, afterClosing = false)
    val landsNextMonth = firstInstallmentLandsOnStatement(statementStart, purchase, afterClosing = true)
    val offersStatementChoice = landsInOwnMonth || (!defaultOnStatement && landsNextMonth)
    val onNextStatement = (afterClosing ?: !defaultOnStatement) && landsNextMonth
    val month = countingMonth(purchase, onNextStatement)
    val paidByHand = !autoSettle && statementStart != null
    val statementDate = statementPaymentDate(statementStart, closingDay, month).takeIf { !paidByHand }
    val onStatement = statementDate != null && today >= statementDate
    val firstMonthHasNoStatement = offersStatementChoice && !onNextStatement && !landsInOwnMonth
    val waitsForStatement = statementDate != null && today < statementDate
    val canPayAhead = !onStatement && (purchase > today || waitsForStatement)
    val outcome = when {
        onStatement -> FirstInstallmentOutcome.ON_STATEMENT
        settled -> if (canPayAhead) FirstInstallmentOutcome.PAID_AHEAD else FirstInstallmentOutcome.PAID
        else -> FirstInstallmentOutcome.PENDING
    }
    return InstallmentStart(
        hasStatement = statementStart != null,
        offersStatementChoice = offersStatementChoice,
        paidByHand = paidByHand,
        onNextStatement = onNextStatement,
        firstMonthHasNoStatement = firstMonthHasNoStatement,
        outcome = outcome,
        canPayAhead = canPayAhead,
        offersSettledChoice = !onStatement &&
            (paidByHand || !offersStatementChoice || firstMonthHasNoStatement || canPayAhead),
    )
}
