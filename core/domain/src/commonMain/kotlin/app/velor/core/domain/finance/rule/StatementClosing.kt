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

/** Whether the statement month of an installment dated [date] that goes on the next statement ended before [today]. */
fun nextStatementMonthEnded(date: LocalDate, today: LocalDate): Boolean =
    countingMonth(date, onNextStatement = true) < today.yearMonth

/**
 * How many installments of a purchase dated [purchase] in [count] parts, all on the next statement, are created paid:
 * the ones whose statement month already ended ([nextStatementMonthEnded]) and, when [keepFirst], the first one.
 */
fun nextStatementInstallmentsPaidOnCreation(
    purchase: LocalDate,
    count: Int,
    today: LocalDate,
    keepFirst: Boolean,
): Int = (1..count).count { number ->
    (keepFirst && number == 1) || nextStatementMonthEnded(installmentDate(purchase, number), today)
}

/**
 * Whether [transaction] follows the statement of [account]: a marked installment, or one that follows the account
 * option, counting from the first statement month. Unlike the ledger rule behind [Ledger.isSettled], it does not stop
 * at the current month, so a future installment also follows it.
 */
fun followsStatement(account: FinancialAccount?, transaction: FinancialTransaction): Boolean {
    val settleFrom = account?.settleInstallmentsFrom?.yearMonth ?: return transaction.onNextStatement
    return (transaction.onNextStatement || transaction.autoSettle) && transaction.countingMonth >= settleFrom
}

data class StatementPosition(
    val month: YearMonth,
    val followsStatement: Boolean,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
)

/**
 * Where the installment [transaction] of [series] sits in the statements of [account], or null for what is not an
 * installment or has no statement to be in. [members] are the transactions of the series.
 */
fun statementPositionOf(
    series: TransactionSeries,
    members: List<FinancialTransaction>,
    transaction: FinancialTransaction,
    account: FinancialAccount?,
    today: LocalDate,
    now: Instant,
): StatementPosition? {
    if (series.kind != SeriesKind.INSTALLMENT) return null
    if (account?.settleInstallmentsFrom == null && !transaction.onNextStatement) return null
    val moves = statementMoveAvailability(series, members, transaction.id, account, today, now)
    return StatementPosition(
        month = transaction.countingMonth,
        followsStatement = followsStatement(account, transaction),
        canGoBack = moves.canGoBack,
        canGoForward = moves.canGoForward,
    )
}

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
 * date or in the next one. Payment dates, ids and amounts stay, and an installment paid by hand stays paid. Turning
 * the mark on keeps as paid (on its own date) an installment the statement was settling whose new statement month
 * already started, so a past payment is never undone. Fails with
 * [FinanceError.InvalidSeriesLink] for series that are not installments, [FinanceError.OccurrenceNotInSeries] for an
 * unknown target, [FinanceError.StatementNotEnabled] when turning the mark on for an account without a statement and
 * [FinanceError.StatementMoveBlocked] when the target already has the wanted state, when turning it on would count the
 * target before the statement is valid, or when turning it off would leave it in the same statement as the previous
 * installment. Turning it off is allowed with or without a statement; an installment dated before the statement is
 * valid just stays pending. The target goes back to settling with the statement when the mark is turned off, unless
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
    val turnOn = direction == StatementDirection.NEXT
    val settleFrom = account?.settleInstallmentsFrom
    if (turnOn && settleFrom == null) return FinanceError.StatementNotEnabled.failure()
    val newMonth = countingMonth(target.date, turnOn)
    val previousMonth = transactions.filter { (it.installmentNumber ?: 0) < number }
        .maxByOrNull { it.installmentNumber ?: 0 }?.countingMonth
    val blocked = target.onNextStatement == turnOn ||
        (turnOn && settleFrom != null && newMonth < settleFrom.yearMonth) ||
        (previousMonth != null && newMonth <= previousMonth)
    if (blocked) return FinanceError.StatementMoveBlocked.failure()
    val currentMonth = today.yearMonth
    val moved = transactions.filter { (it.installmentNumber ?: 0) >= number && it.onNextStatement != turnOn }.map {
        val rejoins = !turnOn && it.id == targetId && it.settledOn == null
        val keepsPayment = turnOn && it.settledOn == null && isOnStatement(it, account, currentMonth) &&
            countingMonth(it.date, onNextStatement = true) <= currentMonth
        it.copy(
            onNextStatement = turnOn,
            autoSettle = it.autoSettle || rejoins,
            settledOn = if (keepsPayment) paymentDateOnOwnDate(it.date) else it.settledOn,
            updatedAt = now,
        )
    }
    return moved.validatedAll().flatMap { SeriesWrite(series = null, upserts = it, at = now).success() }
}
