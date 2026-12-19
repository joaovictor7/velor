package app.velor.core.domain.finance.rule

import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import kotlinx.datetime.yearMonth

const val LAST_ACCESS_ENTRIES = 5

/**
 * The summary of the current month for the sign-in screen: the latest [LAST_ACCESS_ENTRIES] entries up to today
 * with no amount (only whether it is income), and the confirmed spending of each day as a share of the highest day.
 */
fun Ledger.toLastAccess(userId: String): LastAccessSnapshot {
    val month = today.yearMonth
    val accountsById = accounts.associateBy { it.id }
    val entries = latestTransactions(LAST_ACCESS_ENTRIES, month).map {
        val account = accountsById[it.accountId]
        LastAccessEntry(
            day = it.date.day,
            sigla = account?.sigla.orEmpty(),
            name = it.description.ifBlank { account?.name.orEmpty() },
            income = it.amountCents > 0,
        )
    }
    return LastAccessSnapshot(
        userId = userId,
        month = month,
        today = today.day,
        entries = entries,
        spendingShares = dailySpendingShares(),
    )
}
