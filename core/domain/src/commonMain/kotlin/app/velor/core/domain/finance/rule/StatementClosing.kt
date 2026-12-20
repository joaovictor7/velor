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
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.time.Instant

enum class StatementDirection { NEXT, PREVIOUS }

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
 * Turns the "next statement" mark on ([StatementDirection.NEXT]) or off ([StatementDirection.PREVIOUS]) for the
 * installment [targetId] and the following ones, without touching any date: the installment counts in the month of its
 * date or in the next one. Payment dates, ids and amounts stay, and an installment paid by hand stays paid. Fails with
 * [FinanceError.InvalidSeriesLink] for series that are not installments, [FinanceError.OccurrenceNotInSeries] for an
 * unknown target, [FinanceError.StatementNotEnabled] when turning the mark on for an account without a statement and
 * [FinanceError.StatementMoveBlocked] when the target already has the wanted state, when turning it on would count the
 * target before the statement is valid, or when turning it off would leave it in the same statement as the previous
 * installment or before the statement is valid. The target goes back to settling with the statement when the mark is
 * turned off, unless it was paid by hand.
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
    val turnOn = direction == StatementDirection.NEXT
    val settleFrom = account?.settleInstallmentsFrom
    if (turnOn && settleFrom == null) return FinanceError.StatementNotEnabled.failure()
    val newMonth = countingMonth(target.date, turnOn)
    val previousMonth = transactions.filter { (it.installmentNumber ?: 0) < number }
        .maxByOrNull { it.installmentNumber ?: 0 }?.countingMonth
    val blocked = target.onNextStatement == turnOn ||
        (settleFrom != null && newMonth < settleFrom.yearMonth) ||
        (previousMonth != null && newMonth <= previousMonth)
    if (blocked) return FinanceError.StatementMoveBlocked.failure()
    val moved = transactions.filter { (it.installmentNumber ?: 0) >= number && it.onNextStatement != turnOn }.map {
        val rejoins = !turnOn && it.id == targetId && it.settledOn == null
        it.copy(onNextStatement = turnOn, autoSettle = it.autoSettle || rejoins, updatedAt = now)
    }
    return moved.validatedAll().flatMap { SeriesWrite(series = null, upserts = it, at = now).success() }
}
