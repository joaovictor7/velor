package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

private const val FULL_SHARE = 100

/**
 * Confirmed spending of each day of the current month as a share (0 to 100) of the highest day, index 0 being day 1.
 * Entries left out of the totals and accounts outside the month flow do not count.
 */
fun Ledger.dailySpendingShares(): List<Int> {
    val month = today.yearMonth
    val countingAccounts = accounts.filter { it.countsInMonthFlow }.map { it.id }.toSet()
    val spending = LongArray(month.numberOfDays)
    transactions.forEach {
        if (it.type == TransactionType.EXPENSE && it.date.yearMonth == month && !it.excludedFromTotals &&
            it.accountId in countingAccounts && isSettled(it)
        ) {
            spending[it.date.day - 1] += -it.amountCents
        }
    }
    val peak = spending.max().coerceAtLeast(1L)
    return spending.map { (it.coerceAtLeast(0L) * FULL_SHARE / peak).toInt() }
}

/** Days of the current month that have something to resolve (the same pending set as [Ledger.toResolve]). */
fun Ledger.dueDays(): Set<Int> {
    val month = today.yearMonth
    return toResolve().filter { it.date.yearMonth == month }.map { it.date.day }.toSet()
}

/**
 * The newest [limit] transactions dated up to today, adjustments left out, newest first; only those of [month] when
 * it is given.
 */
fun Ledger.latestTransactions(limit: Int, month: YearMonth? = null): List<FinancialTransaction> = transactions
    .filter {
        it.type != TransactionType.ADJUSTMENT && it.date <= today && (month == null || it.date.yearMonth == month)
    }
    .sortedWith(compareByDescending<FinancialTransaction> { it.date }.thenByDescending { it.createdAt })
    .take(limit)
