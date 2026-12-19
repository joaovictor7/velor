package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import kotlinx.datetime.yearMonth

const val LAST_ACCESS_ENTRIES = 5
private const val FULL_SHARE = 100

/**
 * The summary of the current month for the sign-in screen: the latest [LAST_ACCESS_ENTRIES] entries up to today
 * with no amount (only whether it is income), and the confirmed spending of each day as a share of the highest day.
 */
fun Ledger.toLastAccess(userId: String): LastAccessSnapshot {
    val month = today.yearMonth
    val accountsById = accounts.associateBy { it.id }
    val entries = transactions
        .filter { it.type != TransactionType.ADJUSTMENT && it.date <= today && it.date.yearMonth == month }
        .sortedWith(compareByDescending<FinancialTransaction> { it.date }.thenByDescending { it.createdAt })
        .take(LAST_ACCESS_ENTRIES)
        .map {
            val account = accountsById[it.accountId]
            LastAccessEntry(
                day = it.date.day,
                sigla = account?.sigla.orEmpty(),
                name = it.description.ifBlank { account?.name.orEmpty() },
                income = it.amountCents > 0,
            )
        }
    val spending = LongArray(month.numberOfDays)
    transactions.forEach {
        if (it.type == TransactionType.EXPENSE && it.date.yearMonth == month && !it.excludedFromTotals &&
            accountsById[it.accountId]?.countsInMonthFlow == true && isSettled(it)
        ) {
            spending[it.date.day - 1] += -it.amountCents
        }
    }
    val peak = spending.max().coerceAtLeast(1L)
    return LastAccessSnapshot(
        userId = userId,
        month = month,
        today = today.day,
        entries = entries,
        spendingShares = spending.map { (it.coerceAtLeast(0L) * FULL_SHARE / peak).toInt() },
    )
}
