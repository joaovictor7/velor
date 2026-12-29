package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

data class SeriesScopeReach(
    val scope: SeriesScope,
    val reached: List<FinancialTransaction>,
    val valueChangeable: List<FinancialTransaction>,
    val followsFuture: Boolean,
    val available: Boolean,
)

/** Purchase total in signed cents like every amount: [currentCents] now and [newCents] after an edit. */
data class InstallmentPurchaseTotals(val currentCents: Long, val newCents: Long)

fun seriesScopeReaches(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): List<SeriesScopeReach>? {
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return null
    val ledger = Ledger(accounts, transactions, today)
    val order = compareBy<FinancialTransaction>({ it.installmentNumber ?: 0 }, { it.scheduleMonth() }, { it.date })
    val generatesMore = series.generatesAfterLast(transactions)
    return SeriesScope.entries.map { scope ->
        val reached = transactions.affectedBy(target, scope).sortedWith(order)
        val followsFuture = generatesMore &&
            (scope == SeriesScope.THIS_AND_NEXT || scope == SeriesScope.WHOLE_SERIES)
        val reachesOthers = reached.any { it.id != target.id }
        SeriesScopeReach(
            scope = scope,
            reached = reached,
            valueChangeable = ledger.valueChangedBy(transactions, target, scope).sortedWith(order),
            followsFuture = followsFuture,
            available = when (scope) {
                SeriesScope.THIS_ONLY, SeriesScope.WHOLE_SERIES -> true
                SeriesScope.THIS_AND_PREVIOUS -> reachesOthers
                SeriesScope.THIS_AND_NEXT -> reachesOthers || followsFuture
            },
        )
    }
}

fun installmentPurchaseTotals(
    series: TransactionSeries,
    transactions: List<FinancialTransaction>,
    targetId: String,
    scope: SeriesScope,
    newAmountCents: Long,
    accounts: List<FinancialAccount>,
    today: LocalDate,
): InstallmentPurchaseTotals? {
    if (series.kind != SeriesKind.INSTALLMENT) return null
    val target = transactions.firstOrNull { it.id == targetId && it.seriesId == series.id } ?: return null
    val changed = Ledger(accounts, transactions, today).valueChangedBy(transactions, target, scope)
    val current = transactions.sumOf { it.amountCents }
    return InstallmentPurchaseTotals(current, current + changed.sumOf { newAmountCents - it.amountCents })
}

internal fun TransactionSeries.generatesAfterLast(transactions: List<FinancialTransaction>): Boolean {
    val interval = kind.intervalMonths ?: return false
    val end = endDate ?: return true
    val last = transactions.maxOfOrNull { it.scheduleMonth() } ?: return true
    return dateInMonth(last.plus(interval, DateTimeUnit.MONTH), dayOfMonth) <= end
}
