package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.TransactionSeries

/** Whether another account that is not archived already uses [sigla] (compared in upper case, trimmed). */
fun List<FinancialAccount>.isSiglaTaken(sigla: String, exceptId: String?): Boolean {
    val normalized = sigla.trim().uppercase()
    if (normalized.isEmpty()) return false
    return any { it.id != exceptId && !it.isArchived && it.sigla == normalized }
}

/**
 * Whether the account [accountId] can be deleted: it has no transactions and no series, even one without occurrences.
 */
fun canDeleteAccount(accountId: String, hasTransactions: Boolean, series: List<TransactionSeries>): Boolean =
    !hasTransactions && series.none { it.accountId == accountId }
