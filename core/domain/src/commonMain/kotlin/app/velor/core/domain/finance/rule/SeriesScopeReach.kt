package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * What choosing [scope] changes: the [changed] transactions, in order, and the paid ones of the range that stay as
 * they are ([keptPaid]). [followsFuture] is true when occurrences not created yet will follow the new values.
 */
data class SeriesScopeReach(
    val scope: SeriesScope,
    val changed: List<FinancialTransaction>,
    val keptPaid: List<FinancialTransaction>,
    val followsFuture: Boolean,
)

/** Purchase total in signed cents like every amount: [currentCents] now and [newCents] after an edit. */
data class InstallmentPurchaseTotals(val currentCents: Long, val newCents: Long)

/**
 * The reach of "only this" and "this and next" for [targetId], for the sheet that asks which one to edit: "only this"
 * changes the target, paid or not; "this and next" changes the pending transactions from the target on, never the paid
 * ones, and on a recurring series also the ones not created yet. Null when the target is not in [transactions].
 */
fun seriesScopeReaches(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): List<SeriesScopeReach>? {
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return null
    val ledger = Ledger(accounts, transactions, today)
    val range = transactions.affectedBy(target, SeriesScope.THIS_AND_NEXT)
    val changedFromHere = ledger.changedBy(transactions, target, SeriesScope.THIS_AND_NEXT)
    val order = compareBy<FinancialTransaction>({ it.installmentNumber ?: 0 }, { it.scheduleMonth() }, { it.date })
    return listOf(
        SeriesScopeReach(SeriesScope.THIS_ONLY, listOf(target), emptyList(), followsFuture = false),
        SeriesScopeReach(
            scope = SeriesScope.THIS_AND_NEXT,
            changed = changedFromHere.sortedWith(order),
            keptPaid = range.filter { it !in changedFromHere }.sortedWith(order),
            followsFuture = series.generatesAfterLast(transactions),
        ),
    )
}

/**
 * The purchase total of an installment series now (the sum of its transactions) and after giving the transactions
 * [scope] reaches the amount [newAmountCents]; the other installments keep theirs. Null for series that are not
 * installments, for an unknown target and for [SeriesScope.WHOLE_SERIES].
 */
fun installmentPurchaseTotals(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    newAmountCents: Long,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): InstallmentPurchaseTotals? {
    if (series.kind != SeriesKind.INSTALLMENT || scope == SeriesScope.WHOLE_SERIES) return null
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return null
    val changed = Ledger(accounts, transactions, today).changedBy(transactions, target, scope)
    val current = transactions.sumOf { it.amountCents }
    return InstallmentPurchaseTotals(current, current + changed.sumOf { newAmountCents - it.amountCents })
}

private fun TransactionSeries.generatesAfterLast(transactions: List<FinancialTransaction>): Boolean {
    val interval = kind.intervalMonths ?: return false
    val end = endDate ?: return true
    val last = transactions.maxOfOrNull { it.scheduleMonth() } ?: return true
    return dateInMonth(last.plus(interval, DateTimeUnit.MONTH), dayOfMonth) <= end
}
