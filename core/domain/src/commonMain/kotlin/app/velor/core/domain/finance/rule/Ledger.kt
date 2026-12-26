package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.FinanceLimits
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

data class CurrencyAmount(val currency: String, val cents: Long)

/** The total in the principal currency, if any, apart from the totals in every other currency. */
data class SplitTotals(val principalCents: Long?, val others: List<CurrencyAmount>)

fun List<CurrencyAmount>.splitByPrincipal(principal: String) =
    SplitTotals(firstOrNull { it.currency == principal }?.cents, filter { it.currency != principal })

data class CurrencyTotal(val currency: String, val balanceCents: Long, val forecastCents: Long)

/**
 * An installment counting in [month] is settled by an account with the option on since [settleFrom], up to
 * [currentMonth].
 */
fun settlesInstallmentOn(settleFrom: LocalDate?, month: YearMonth, currentMonth: YearMonth): Boolean =
    settleFrom != null && month >= settleFrom.yearMonth && month <= currentMonth

/** The one rule for "on the statement": an installment that follows the option of [account] up to [currentMonth]. */
internal fun isOnStatement(
    transaction: FinancialTransaction,
    account: FinancialAccount?,
    currentMonth: YearMonth,
): Boolean = transaction.isInstallment && transaction.autoSettle &&
    settlesInstallmentOn(account?.settleInstallmentsFrom, transaction.countingMonth, currentMonth)

/**
 * Pure view over [accounts] and [transactions] as of [today]. For balances, [transactions] must hold every
 * transaction not deleted; no function reads the clock. Amounts of different currencies are never added: totals,
 * month summaries and rankings take only the accounts in [principalCurrency] unless a currency is given, and the
 * other currencies have one total each ([otherCurrencyTotals]). The currency of a transaction is the one of its
 * account. [unsentTransactionIds] and [unsentAccountIds] are the transactions and accounts whose latest change a
 * synchronization can still send.
 */
class Ledger(
    val accounts: List<FinancialAccount>,
    val transactions: List<FinancialTransaction>,
    val today: LocalDate,
    val principalCurrency: String = FinanceLimits.DEFAULT_CURRENCY,
    val unsentTransactionIds: Set<String> = emptySet(),
    val unsentAccountIds: Set<String> = emptySet(),
) {
    private val accountsById = accounts.associateBy { it.id }
    private val currentMonth = today.yearMonth

    /** Settled when it is marked as paid or is an installment on the statement of an account that settles them. */
    fun status(transaction: FinancialTransaction): TransactionStatus = when {
        transaction.settled -> TransactionStatus.SETTLED
        isOnStatement(transaction) -> TransactionStatus.ON_STATEMENT
        else -> TransactionStatus.PENDING
    }

    fun isUnsent(transaction: FinancialTransaction) = transaction.id in unsentTransactionIds

    fun isUnsent(account: FinancialAccount) = account.id in unsentAccountIds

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

    fun totalBalance(currency: String = principalCurrency): Long =
        accountsById.values.filter { it.countsInBalance && it.currency == currency }.sumOf { balance(it.id) }

    /** Currencies other than the principal that have an account counting in the balance, in code order. */
    fun otherCurrencies(): List<String> = accounts
        .filter { it.countsInBalance && it.currency != principalCurrency }
        .map { it.currency }.distinct().sorted()

    /**
     * Whether a screen has to say that it counts the principal currency only: one of [accounts] is in another one and
     * is not archived, or one of [entries] is of such an account, as origin or destination, archived or not.
     */
    fun hasOtherCurrencies(
        entries: List<FinancialTransaction>,
        accounts: List<FinancialAccount> = this.accounts,
    ): Boolean {
        val others = accounts.filter { it.currency != principalCurrency }
        val ids = others.mapTo(mutableSetOf()) { it.id }
        return others.any { !it.isArchived } || entries.any { it.accountId in ids || it.counterAccountId in ids }
    }

    /** Balance and forecast of each currency other than the principal, in code order. */
    fun otherCurrencyTotals(month: YearMonth = currentMonth): List<CurrencyTotal> = otherCurrencies().map {
        CurrencyTotal(it, totalBalance(it), totalForecast(month, it))
    }

    /** Balance plus every pending transaction dated up to the end of [month], overdue ones included. */
    fun forecastBalance(accountId: String, month: YearMonth = currentMonth): Long {
        if (month == currentMonth) return currentForecasts[accountId] ?: 0L
        return balance(accountId) + pendingUpTo(month).sumOf { effectOn(it, accountId) }
    }

    fun totalForecast(month: YearMonth = currentMonth, currency: String = principalCurrency): Long =
        accountsById.values.filter { it.countsInBalance && it.currency == currency }
            .sumOf { forecastBalance(it.id, month) }

    fun monthSummary(month: YearMonth = currentMonth, currency: String = principalCurrency): MonthSummary =
        summarize(countedEntries(DateRange(month.firstDay, month.lastDay), currency = currency))

    /**
     * The last day the totals of a period ending on [end] reach: the end of its month when it reaches today (an entry
     * can be dated later: an installment on the statement, a payment made in advance, a bill still to pay).
     */
    fun countedEnd(end: LocalDate): LocalDate = if (end >= today) end.yearMonth.lastDay else end

    /**
     * The one rule behind every income and expense total: entries that count in the totals ([countsInTotals]) dated
     * from [range] start up to [countedEnd] of its end. Pending ones are
     * left out without [includePending]. Only the accounts in [currency] take part. An installment on the next
     * statement counts from the first day of the statement month ([countingDate]), paid or not.
     */
    internal fun countedEntries(
        range: DateRange,
        includePending: Boolean = true,
        currency: String = principalCurrency,
    ): List<FinancialTransaction> {
        val end = countedEnd(range.end)
        return transactions.filter {
            it.countsInTotals(currency) && it.countingDate >= range.start && it.countingDate <= end &&
                (includePending || isSettled(it))
        }
    }

    /**
     * Confirmed and pending income and expense of one account in [month], as that account sees it: no transfers or
     * adjustments, and entries left out of the totals stay out, but the account does not need to count in the balance.
     */
    fun accountMonthSummary(accountId: String, month: YearMonth): MonthSummary = summarize(
        transactions.filter { it.accountId == accountId && it.countingMonth == month && it.countsInAccountSummary() },
    )

    /** Net of the [group] as [accountMonthSummary] counts it, or null when none of it counts. */
    fun accountGroupTotal(group: StatementGroup): Long? =
        group.transactions.filter { it.countsInAccountSummary() }.takeIf { it.isNotEmpty() }?.sumOf { it.amountCents }

    private fun FinancialTransaction.countsInAccountSummary() =
        !excludedFromTotals && (type == TransactionType.INCOME || type == TransactionType.EXPENSE)

    /**
     * Net of the income and expense among [entries] that count in the month totals, pending ones included, by
     * currency, the principal first and then by code. An installment on the next statement never counts here: it
     * counts in the month of its statement, not on the day it is listed.
     */
    fun countedTotals(entries: List<FinancialTransaction>): List<CurrencyAmount> =
        totalsByCurrency(entries.filter { it.countsInFlow() && !it.onNextStatement })

    internal fun nextStatementTotals(entries: List<FinancialTransaction>): List<CurrencyAmount> =
        totalsByCurrency(entries.filter { it.countsInFlow() })

    /**
     * Net of the [entries] that count in the totals in the principal currency, by the rule of the month summary:
     * no transfers, adjustments, entries left out of the totals or other currencies. Pending ones are included.
     */
    fun principalTotalCents(entries: List<FinancialTransaction>): Long =
        entries.filter { it.countsInTotals() }.sumOf { it.amountCents }

    /**
     * Net of the pending income and expense that count in the month totals ([toResolve] without transfers), by
     * currency, the principal first and then by code.
     */
    fun toResolveTotals(): List<CurrencyAmount> = totalsByCurrency(toResolve().filter { it.countsInFlow() })

    private fun totalsByCurrency(entries: List<FinancialTransaction>): List<CurrencyAmount> {
        val sums = entries.filter { it.accountId in accountsById }
            .groupBy { accountsById.getValue(it.accountId).currency }
            .mapValues { entry -> entry.value.sumOf { it.amountCents } }
        return sums.keys.sortedWith(compareBy({ it != principalCurrency }, { it }))
            .map { CurrencyAmount(it, sums.getValue(it)) }
    }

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

    /** Pending transactions counting up to the end of the current month, earlier months included, by due date. */
    fun toResolve(): List<FinancialTransaction> = pendingUpTo(currentMonth)
        .sortedWith(compareBy({ it.dueDate }, { it.id }))

    private fun isOnStatement(transaction: FinancialTransaction) =
        isOnStatement(transaction, accountsById[transaction.accountId], currentMonth)

    private fun pendingUpTo(month: YearMonth) =
        transactions.filter { !isSettled(it) && it.countingMonth <= month }

    private fun FinancialTransaction.countsInFlow() =
        (type == TransactionType.INCOME || type == TransactionType.EXPENSE) &&
            !excludedFromTotals &&
            accountsById[accountId]?.countsInMonthFlow == true

    internal fun FinancialTransaction.countsInTotals(currency: String = principalCurrency) =
        countsInFlow() && accountsById[accountId]?.currency == currency

    internal fun FinancialTransaction.inPrincipalCurrency() = accountsById[accountId]?.currency == principalCurrency

    private fun apply(totals: MutableMap<String, Long>, transaction: FinancialTransaction) {
        totals[transaction.accountId]?.let { totals[transaction.accountId] = it + transaction.amountCents }
        val counter = transaction.counterAccountId
        if (counter != null && counter != transaction.accountId) {
            totals[counter]?.let { totals[counter] = it + transaction.counterEffectCents }
        }
    }

    private fun effectOn(transaction: FinancialTransaction, accountId: String): Long = when (accountId) {
        transaction.accountId -> transaction.amountCents
        transaction.counterAccountId -> transaction.counterEffectCents
        else -> 0L
    }
}
