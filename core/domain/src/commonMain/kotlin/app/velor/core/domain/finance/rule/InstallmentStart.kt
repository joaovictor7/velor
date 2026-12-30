package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate

data class InstallmentStart(
    val hasStatement: Boolean,
    val offersStatementChoice: Boolean,
    val paidByHand: Boolean,
    val onNextStatement: Boolean,
    val firstMonthHasNoStatement: Boolean,
    val paidByStatement: Boolean,
) {
    val firstOnStatement get() = !onNextStatement
}

fun planInstallmentStart(
    purchase: LocalDate,
    settleFrom: LocalDate?,
    closingDay: Int?,
    today: LocalDate,
    afterClosing: Boolean?,
    autoSettle: Boolean,
): InstallmentStart {
    val defaultOnStatement = closingDay == null || purchaseEntersStatementOfItsMonth(closingDay, purchase)
    val landsInOwnMonth = hasStatementIn(settleFrom, closingDay, countingMonth(purchase, onNextStatement = false))
    val landsNextMonth = hasStatementIn(settleFrom, closingDay, countingMonth(purchase, onNextStatement = true))
    val offersStatementChoice = landsInOwnMonth || (!defaultOnStatement && landsNextMonth)
    val onNextStatement = (afterClosing ?: !defaultOnStatement) && landsNextMonth
    val hasStatement = settleFrom != null && closingDay != null
    val paidByHand = !autoSettle && hasStatement
    val month = countingMonth(purchase, onNextStatement)
    return InstallmentStart(
        hasStatement = hasStatement,
        offersStatementChoice = offersStatementChoice,
        paidByHand = paidByHand,
        onNextStatement = onNextStatement,
        firstMonthHasNoStatement = offersStatementChoice && !onNextStatement && !landsInOwnMonth,
        paidByStatement = !paidByHand && hasStatementIn(settleFrom, closingDay, month) && today >= purchase,
    )
}
