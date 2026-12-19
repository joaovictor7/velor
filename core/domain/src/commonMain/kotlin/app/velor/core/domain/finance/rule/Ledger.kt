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

/** An installment dated [date] is settled by an account with the option on since [settleFrom], up to [currentMonth]. */
fun settlesInstallmentOn(settleFrom: LocalDate?, date: LocalDate, currentMonth: YearMonth): Boolean {
    if (settleFrom == null) return false
    val month = date.yearMonth
    return month >= settleFrom.yearMonth && month <= currentMonth
}

/** The one rule for "on the statement": an installment that follows the option of [account] up to [currentMonth]. */
internal fun isOnStatement(
    transaction: FinancialTransaction,
    account: FinancialAccount?,
    currentMonth: YearMonth,
): Boolean = transaction.isInstallment && transaction.autoSettle &&
    settlesInstallmentOn(account?.settleInstallmentsFrom, transaction.date, currentMonth)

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

    private val balances: Map<String, Long> by lazy {
        val totals = accounts.associate { it.id to it.openingBalanceCents }.toMutableMap()
        transactions.filter(::isSettled).forEach { apply(totals, it) }
        totals
    }

    private val currentForecasts: Map<String, Long> by lazy {
        val totals = balances.toMutableMap()
        pendingUpTo(currentMonth).forEach { apply(totals, it) }
        totals
    }

    fun balance(accountId: String): Long = balances[accountId] ?: 0L

    /** [balance] as if the settled transaction [excludedId] did not exist; same as [balance] when it is not settled. */
    fun balanceWithout(accountId: String, excludedId: String): Long {
        val excluded = transactions.firstOrNull { it.id == excludedId && isSettled(it) } ?: return balance(accountId)
        return balance(accountId) - effectOn(excluded, accountId)
    }

    fun totalBalance(): Long = accountsById.values.filter { it.countsInBalance }.sumOf { balance(it.id) }

    /** Balance plus every pending transaction dated up to the end of [month], overdue ones included. */
    fun forecastBalance(accountId: String, month: YearMonth = currentMonth): Long {
        if (month == currentMonth) return currentForecasts[accountId] ?: 0L
        return balance(accountId) + pendingUpTo(month).sumOf { effectOn(it, accountId) }
    }

    fun totalForecast(month: YearMonth = currentMonth): Long =
        accountsById.values.filter { it.countsInBalance }.sumOf { forecastBalance(it.id, month) }

    fun monthSummary(month: YearMonth = currentMonth): MonthSummary =
        summarize(countedEntries(DateRange(month.firstDay, month.lastDay)))

    /**
     * The one rule behind every income and expense total: entries that count in the totals ([countsInTotals]) dated
     * from [range] start. A confirmed one counts up to the end of the month when [range] reaches today (it can be dated
     * later: an installment on the statement, a payment made in advance); a pending one only up to the [range] end, and
     * not at all without [includePending].
     */
    internal fun countedEntries(range: DateRange, includePending: Boolean = true): List<FinancialTransaction> {
        val confirmedEnd = if (range.end >= today) range.end.yearMonth.lastDay else range.end
        return transactions.filter {
            it.countsInTotals() && it.date >= range.start &&
                if (isSettled(it)) it.date <= confirmedEnd else includePending && it.date <= range.end
        }
    }

    /**
     * Confirmed and pending income and expense of one account in [month], as that account sees it: no transfers or
     * adjustments, and entries left out of the totals stay out, but the account does not need to count in the balance.
     */
    fun accountMonthSummary(accountId: String, month: YearMonth): MonthSummary = summarize(
        transactions.filter {
            it.accountId == accountId && it.date.yearMonth == month && !it.excludedFromTotals &&
                (it.type == TransactionType.INCOME || it.type == TransactionType.EXPENSE)
        },
    )

    /**
     * Net of the income and expense among [entries] that count in the month totals (same rule as [monthSummary]),
     * pending ones included; null when none counts.
     */
    fun countedTotal(entries: List<FinancialTransaction>): Long? =
        entries.filter { it.countsInTotals() }.takeIf { it.isNotEmpty() }?.sumOf { it.amountCents }

    private fun summarize(entries: List<FinancialTransaction>): MonthSummary {
        var income = 0L
        var expense = 0L
        var pendingIncome = 0L
        var pendingExpense = 0L
        entries.forEach {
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
        return FreePerDay(cents = leftover / daysLeftInMonth(), overspent = false)
    }

    /** Days from today to the end of the current month, today included. */
    fun daysLeftInMonth(): Int = (currentMonth.lastDay.toEpochDays() - today.toEpochDays() + 1).toInt()

    /**
     * Confirmed expense of [month] (the "Saiu" of the summary) per day: spread over the days already gone, today
     * included, in the current month, and over the whole month once it is over; zero before it starts. Never
     * below zero.
     */
    fun averageSpendPerDay(month: YearMonth = currentMonth): Long {
        val days = when {
            month < currentMonth -> month.numberOfDays
            month == currentMonth -> today.day
            else -> return 0L
        }
        return monthSummary(month).expenseCents.coerceAtLeast(0L) / days
    }

    /** Pending transactions dated up to the end of the current month, earlier months included, by date. */
    fun toResolve(): List<FinancialTransaction> = pendingUpTo(currentMonth)
        .sortedWith(compareBy({ it.date }, { it.id }))

    private fun isOnStatement(transaction: FinancialTransaction) =
        isOnStatement(transaction, accountsById[transaction.accountId], currentMonth)

    private fun pendingUpTo(month: YearMonth) =
        transactions.filter { !isSettled(it) && it.date <= month.lastDay }

    internal fun FinancialTransaction.countsInTotals() =
        (type == TransactionType.INCOME || type == TransactionType.EXPENSE) &&
            !excludedFromTotals &&
            accountsById[accountId]?.countsInMonthFlow == true

    private fun apply(totals: MutableMap<String, Long>, transaction: FinancialTransaction) {
        totals[transaction.accountId]?.let { totals[transaction.accountId] = it + transaction.amountCents }
        val counter = transaction.counterAccountId
        if (counter != null && counter != transaction.accountId) {
            totals[counter]?.let { totals[counter] = it - transaction.amountCents }
        }
    }

    private fun effectOn(transaction: FinancialTransaction, accountId: String): Long = when (accountId) {
        transaction.accountId -> transaction.amountCents
        transaction.counterAccountId -> -transaction.amountCents
        else -> 0L
    }
}
