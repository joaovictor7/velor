package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

data class MonthSummary(
    val incomeCents: Long,
    val expenseCents: Long,
    val pendingIncomeCents: Long,
    val pendingExpenseCents: Long,
) {
    val resultCents get() = incomeCents - expenseCents

    val forecastResultCents get() = resultCents + pendingIncomeCents - pendingExpenseCents
}

data class FreePerDay(val cents: Long, val overspent: Boolean)

/** The one rule for "on the statement": an installment that follows the option of [account] up to [currentMonth]. */
internal fun isOnStatement(
    transaction: FinancialTransaction,
    account: FinancialAccount?,
    currentMonth: YearMonth,
): Boolean {
    if (!transaction.isInstallment || !transaction.autoSettle) return false
    val from = account?.settleInstallmentsFrom ?: return false
    val month = transaction.date.yearMonth
    return month >= from.yearMonth && month <= currentMonth
}

/**
 * Pure view over [accounts] and [transactions] as of [today]. For balances, [transactions] must hold every
 * transaction not deleted; no function reads the clock.
 */
class Ledger(
    val accounts: List<FinancialAccount>,
    val transactions: List<FinancialTransaction>,
    val today: LocalDate,
) {
    private val accountsById = accounts.associateBy { it.id }
    private val currentMonth = today.yearMonth

    /** Settled when it has a payment date or is an installment on the statement of an account that settles them. */
    fun status(transaction: FinancialTransaction): TransactionStatus = when {
        transaction.settledOn != null -> TransactionStatus.SETTLED
        isOnStatement(transaction) -> TransactionStatus.ON_STATEMENT
        else -> TransactionStatus.PENDING
    }

    fun isSettled(transaction: FinancialTransaction) = status(transaction) != TransactionStatus.PENDING

    fun balance(accountId: String): Long {
        val account = accountsById[accountId] ?: return 0L
        return account.openingBalanceCents + transactions.filter(::isSettled).sumOf { effectOn(it, accountId) }
    }

    fun totalBalance(): Long = accountsById.values.filter { it.countsInBalance }.sumOf { balance(it.id) }

    /** Balance plus every pending transaction dated up to the end of [month], overdue ones included. */
    fun forecastBalance(accountId: String, month: YearMonth = currentMonth): Long =
        balance(accountId) + pendingUpTo(month).sumOf { effectOn(it, accountId) }

    fun totalForecast(month: YearMonth = currentMonth): Long =
        accountsById.values.filter { it.countsInBalance }.sumOf { forecastBalance(it.id, month) }

    fun monthSummary(month: YearMonth = currentMonth): MonthSummary {
        var income = 0L
        var expense = 0L
        var pendingIncome = 0L
        var pendingExpense = 0L
        transactions.filter { it.countsInMonth(month) }.forEach {
            val settled = isSettled(it)
            if (it.type == TransactionType.INCOME) {
                if (settled) income += it.amountCents else pendingIncome += it.amountCents
            } else {
                if (settled) expense -= it.amountCents else pendingExpense -= it.amountCents
            }
        }
        return MonthSummary(income, expense, pendingIncome, pendingExpense)
    }

    /** Expected leftover of the current month spread over the days left, today included; never below zero. */
    fun freePerDay(): FreePerDay {
        val leftover = monthSummary(currentMonth).forecastResultCents
        if (leftover < 0) return FreePerDay(cents = 0L, overspent = true)
        val daysLeft = currentMonth.lastDay.toEpochDays() - today.toEpochDays() + 1
        return FreePerDay(cents = leftover / daysLeft, overspent = false)
    }

    /** Pending transactions dated up to the end of the current month, earlier months included, by date. */
    fun toResolve(): List<FinancialTransaction> = pendingUpTo(currentMonth)
        .sortedWith(compareBy({ it.date }, { it.id }))

    private fun isOnStatement(transaction: FinancialTransaction) =
        isOnStatement(transaction, accountsById[transaction.accountId], currentMonth)

    private fun pendingUpTo(month: YearMonth) =
        transactions.filter { !isSettled(it) && it.date <= month.lastDay }

    private fun FinancialTransaction.countsInMonth(month: YearMonth) =
        (type == TransactionType.INCOME || type == TransactionType.EXPENSE) &&
            !excludedFromTotals &&
            date.yearMonth == month &&
            accountsById[accountId]?.countsInMonthFlow == true

    private fun effectOn(transaction: FinancialTransaction, accountId: String): Long = when (accountId) {
        transaction.accountId -> transaction.amountCents
        transaction.counterAccountId -> -transaction.amountCents
        else -> 0L
    }
}
