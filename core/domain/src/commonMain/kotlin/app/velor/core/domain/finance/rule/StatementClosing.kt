package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.time.Instant

enum class StatementDirection(internal val months: Int) { NEXT(1), PREVIOUS(-1) }

/**
 * Whether a purchase made on [purchase] enters the statement of its own month for a statement that closes on
 * [closingDay]: only a purchase before the closing day does, one made on the closing day already goes to the next
 * statement. A month shorter than the day closes on its last day.
 */
fun purchaseEntersStatementOfItsMonth(closingDay: Int, purchase: LocalDate): Boolean =
    purchase.day < dateInMonth(purchase.yearMonth, closingDay).day

/**
 * The default of "first installment on this statement" for a purchase on [purchase]: follows the closing day when
 * the account has one and is on otherwise (an account in the old mode, without a day, settles in the month of the
 * purchase). Only meaningful for an account that settles installments in the month of the purchase.
 */
fun FinancialAccount.firstInstallmentOnStatementByDefault(purchase: LocalDate): Boolean =
    firstInstallmentOnStatementByDefault(statementClosingDay, purchase)

/** Same default for an account whose closing day is [closingDay] (null: the old mode, always on). */
fun firstInstallmentOnStatementByDefault(closingDay: Int?, purchase: LocalDate): Boolean =
    closingDay?.let { purchaseEntersStatementOfItsMonth(it, purchase) } ?: true

/**
 * Whether the first installment of a purchase dated [purchase] lands on a statement of an account that settles from
 * [settleFrom]: the statement decides by the month the first installment falls in, one month after the purchase when
 * [afterClosing].
 */
fun firstInstallmentLandsOnStatement(settleFrom: LocalDate?, purchase: LocalDate, afterClosing: Boolean): Boolean =
    settleFrom != null &&
        purchase.yearMonth.plus(if (afterClosing) 1 else 0, DateTimeUnit.MONTH) >= settleFrom.yearMonth

data class StatementMoveAvailability(val canGoBack: Boolean, val canGoForward: Boolean)

/** Which moves [planStatementMove] accepts for [targetId], so the screen can disable the arrow that would fail. */
fun statementMoveAvailability(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    account: FinancialAccount?,
    today: LocalDate,
    now: Instant,
): StatementMoveAvailability {
    fun accepted(direction: StatementDirection) =
        planStatementMove(series, transactions, targetId, direction, account, today, now) is FinanceResult.Success
    return StatementMoveAvailability(
        canGoBack = accepted(StatementDirection.PREVIOUS),
        canGoForward = accepted(StatementDirection.NEXT),
    )
}

/**
 * Moves the installment [targetId] and the following ones to the next or to the previous statement, one month each,
 * keeping the day of the purchase (a shorter month uses its last day and the next move gets the day back), payment
 * dates, ids and everything else. Fails with [FinanceError.InvalidSeriesLink] for series that are not installments,
 * [FinanceError.OccurrenceNotInSeries] for an unknown target, [FinanceError.StatementNotEnabled] when the account does
 * not settle installments on a statement and [FinanceError.StatementMoveBlocked] when the target would reach the month
 * of the previous installment, go back to a month before the statement is valid, or, for the first installment, go
 * back more than [earliestMonthlyStart] allows. The chosen installment goes back to settling with the statement unless
 * it was paid by hand.
 */
fun planStatementMove(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    direction: StatementDirection,
    account: FinancialAccount?,
    today: LocalDate,
    now: Instant,
): FinanceResult<SeriesWrite> {
    if (series.kind != SeriesKind.INSTALLMENT) return FinanceError.InvalidSeriesLink.failure()
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id }
    val number = target?.installmentNumber ?: return FinanceError.OccurrenceNotInSeries.failure()
    val settleFrom = account?.settleInstallmentsFrom ?: return FinanceError.StatementNotEnabled.failure()
    val moved = transactions.filter { (it.installmentNumber ?: 0) >= number }.map {
        val rejoins = it.id == targetId && it.settledOn == null
        it.copy(
            date = it.shiftedBy(direction.months, series),
            autoSettle = it.autoSettle || rejoins,
            updatedAt = now,
        )
    }
    val newMonth = moved.first { it.id == targetId }.date.yearMonth
    val previousMonth = transactions.filter { (it.installmentNumber ?: 0) < number }
        .maxByOrNull { it.installmentNumber ?: 0 }?.date?.yearMonth
    val beforeStatement = direction == StatementDirection.PREVIOUS && newMonth < settleFrom.yearMonth
    val blocked = beforeStatement || if (previousMonth != null) {
        newMonth <= previousMonth
    } else {
        newMonth < earliestMonthlyStart(today).yearMonth
    }
    if (blocked) return FinanceError.StatementMoveBlocked.failure()
    val first = moved.firstOrNull { it.installmentNumber == 1 }
    val updatedSeries = first?.let { series.copy(startDate = it.date, updatedAt = now) }
    return moved.validatedAll().flatMap { SeriesWrite(series = updatedSeries, upserts = it, at = now).success() }
}

private fun FinancialTransaction.shiftedBy(months: Int, series: TransactionSeries): LocalDate {
    val month: YearMonth = date.yearMonth
    val clamped = date.day == month.numberOfDays && series.dayOfMonth > date.day
    val day = if (clamped) series.dayOfMonth else date.day
    return dateInMonth(month.plus(months, DateTimeUnit.MONTH), day)
}
