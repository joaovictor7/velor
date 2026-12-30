package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth
import kotlin.time.Instant

data class InstallmentSettlementChange(
    val account: FinancialAccount,
    val settledInstallments: List<FinancialTransaction>,
)

/** Turns the option on from the first day of the current month; when it is already on, nothing changes. */
fun FinancialAccount.withInstallmentSettlement(today: LocalDate, now: Instant): FinancialAccount =
    if (settleInstallmentsFrom != null) {
        this
    } else {
        copy(settleInstallmentsFrom = today.yearMonth.firstDay, updatedAt = now)
    }

fun withoutInstallmentSettlement(
    account: FinancialAccount,
    transactions: List<FinancialTransaction>,
    today: LocalDate,
    now: Instant,
): InstallmentSettlementChange {
    val settled = transactions
        .filter { it.accountId == account.id && !it.settled && isOnStatement(it, account, today) }
        .map { it.copy(settled = true, updatedAt = now) }
    val off = account.copy(settleInstallmentsFrom = null, statementClosingDay = null, updatedAt = now)
    return InstallmentSettlementChange(off, settled)
}

/**
 * Back to pending. An installment that would otherwise fall back on the statement of its account (per [ledger]) also
 * leaves the statement, so the account does not settle it again.
 */
fun FinancialTransaction.markPending(ledger: Ledger, now: Instant): FinancialTransaction {
    val pending = copy(settled = false, updatedAt = now)
    val wouldBeOnStatement = ledger.status(pending) == TransactionStatus.ON_STATEMENT
    return if (wouldBeOnStatement) pending.copy(autoSettle = false) else pending
}

fun offStatementDate(
    transaction: FinancialTransaction,
    series: TransactionSeries?,
    account: FinancialAccount?,
): LocalDate? = transaction
    .takeIf { !it.settled && !it.autoSettle && series?.autoSettle == true }
    ?.let { followedStatementDate(it.copy(autoSettle = true), account) }

enum class ClosingDayEffect { BACK_TO_PENDING, BECOMES_PAID }

fun closingDayChangeEffect(
    account: FinancialAccount,
    transactions: List<FinancialTransaction>,
    closingDay: Int,
    today: LocalDate,
): ClosingDayEffect? {
    if (account.statementClosingDay == null || account.statementClosingDay == closingDay) return null
    val changed = account.copy(statementClosingDay = closingDay)
    return transactions.filter { it.accountId == account.id && !it.settled }.firstNotNullOfOrNull {
        val before = isOnStatement(it, account, today)
        val after = isOnStatement(it, changed, today)
        when {
            before == after -> null
            before -> ClosingDayEffect.BACK_TO_PENDING
            else -> ClosingDayEffect.BECOMES_PAID
        }
    }
}
