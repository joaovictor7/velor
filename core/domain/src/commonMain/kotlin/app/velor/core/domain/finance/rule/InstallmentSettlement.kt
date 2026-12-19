package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import kotlin.time.Instant

data class InstallmentSettlementChange(
    val account: FinancialAccount,
    val settledInstallments: List<FinancialTransaction>,
)

/** Turns the option on from the first day of the current month, so earlier months stay as they are. */
fun FinancialAccount.withInstallmentSettlement(today: LocalDate, now: Instant) =
    copy(settleInstallmentsFrom = today.yearMonth.firstDay, updatedAt = now)

/**
 * Turns the option off and gives a payment date (day 1 of their month) to the installments it had settled, so
 * they do not go back to pending. [transactions] are the account's transactions not deleted.
 */
fun withoutInstallmentSettlement(
    account: FinancialAccount,
    transactions: List<FinancialTransaction>,
    today: LocalDate,
    now: Instant,
): InstallmentSettlementChange {
    val from = account.settleInstallmentsFrom?.yearMonth
    val current = today.yearMonth
    val settled = transactions.filter { it.isSettledByOption(account, from, current) }
        .map { it.copy(settledOn = it.date.yearMonth.firstDay, updatedAt = now) }
    return InstallmentSettlementChange(account.copy(settleInstallmentsFrom = null, updatedAt = now), settled)
}

private fun FinancialTransaction.isSettledByOption(
    account: FinancialAccount,
    from: YearMonth?,
    current: YearMonth,
): Boolean {
    if (from == null || accountId != account.id || !isInstallment || !autoSettle || settledOn != null) return false
    val month = date.yearMonth
    return month >= from && month <= current
}

fun FinancialTransaction.markSettled(on: LocalDate, now: Instant) = copy(settledOn = on, updatedAt = now)

/** Back to pending; an installment also leaves the statement, otherwise its account would settle it again. */
fun FinancialTransaction.markPending(now: Instant) =
    copy(settledOn = null, autoSettle = if (isInstallment) false else autoSettle, updatedAt = now)
