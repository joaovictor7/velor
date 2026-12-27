package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SupportedCurrencies
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.yearMonth

enum class StatementFilter { ALL, TO_RESOLVE, INCOME, EXPENSE }

data class StatementDay(val date: LocalDate, val transactions: List<FinancialTransaction>)

/** Day total of the statement by currency, the principal first and then by code; empty when nothing counts. */
fun Ledger.dayTotals(day: StatementDay): List<CurrencyAmount> = countedTotals(day.transactions)

/**
 * The marked installments that count in [month] (their statement), dated in the month before. They are listed at
 * the end of the statement of [month] and their [Ledger.groupTotals] is what the days leave out of that month.
 */
data class StatementGroup(val month: YearMonth, val transactions: List<FinancialTransaction>) {
    val purchaseMonth: YearMonth get() = month.minus(1, DateTimeUnit.MONTH)
}

/** Total of the [group] by currency, the principal first; empty when nothing in it counts in the totals. */
fun Ledger.groupTotals(group: StatementGroup): List<CurrencyAmount> = nextStatementTotals(group.transactions)

/** Whether a list of [month] shows this transaction: dated in it, or counting in it as a marked installment. */
fun FinancialTransaction.listedInMonth(month: YearMonth): Boolean =
    date.yearMonth == month || (onNextStatement && countingMonth == month)

/** The titles a row shows for a transfer without description and for a balance adjustment (from the app texts). */
data class GenericEntryTitles(val transfer: String, val adjustment: String)

/**
 * Transactions that match a text typed by the person, ignoring case and accents: description, category (the "Outros"
 * shown for a deleted one included), account names and amount (a transfer between currencies by what left and by what
 * arrived). Null for a blank [query].
 */
class TransactionSearch private constructor(
    private val query: String,
    private val amountQuery: String?,
    private val accountNames: Map<String, String>,
    private val categoryNames: Map<String, String>,
    private val othersNames: Map<TransactionType, String>,
    private val titles: GenericEntryTitles?,
) {
    fun matches(transaction: FinancialTransaction): Boolean =
        transaction.description.foldForSearch().contains(query) ||
            shownCategoryName(transaction)?.contains(query) == true ||
            genericTitle(transaction)?.contains(query) == true ||
            accountNames[transaction.accountId]?.contains(query) == true ||
            transaction.counterAccountId?.let { accountNames[it]?.contains(query) } == true ||
            (amountQuery != null && shownAmounts(transaction).any { it.contains(amountQuery) })

    private fun shownAmounts(transaction: FinancialTransaction): List<String> =
        amountTexts(transaction.amountCents) +
            (transaction.counterAmountCents?.let(::amountTexts) ?: emptyList())

    private fun shownCategoryName(transaction: FinancialTransaction): String? =
        transaction.categoryId?.let(categoryNames::get) ?: othersNames[transaction.type]

    private fun genericTitle(transaction: FinancialTransaction): String? = when {
        titles == null -> null
        transaction.type == TransactionType.ADJUSTMENT -> titles.adjustment
        transaction.type == TransactionType.TRANSFER && transaction.description.isBlank() -> titles.transfer
        else -> null
    }?.foldForSearch()

    companion object {
        operator fun invoke(
            text: String,
            accounts: List<FinancialAccount>,
            categories: List<Category>,
            titles: GenericEntryTitles? = null,
        ): TransactionSearch? {
            val folded = text.trim().foldForSearch()
            if (folded.isEmpty()) return null
            val amount = folded.filterNot { it == ' ' || it == '-' || it == '+' }.removeCurrencySymbol()
            val amountQuery = amount.takeIf {
                it.isNotEmpty() && it.all { char -> char.isDigit() || char == ',' || char == '.' }
            }
            fun othersOf(flow: CategoryFlow) = categories
                .firstOrNull { it.systemKey == DefaultCategory.otherFor(flow).key }?.name?.foldForSearch()
            return TransactionSearch(
                query = folded,
                amountQuery = amountQuery,
                accountNames = accounts.associate { it.id to it.name.foldForSearch() },
                categoryNames = categories.associate { it.id to it.name.foldForSearch() },
                othersNames = listOfNotNull(
                    othersOf(CategoryFlow.EXPENSE)?.let { TransactionType.EXPENSE to it },
                    othersOf(CategoryFlow.INCOME)?.let { TransactionType.INCOME to it },
                ).toMap(),
                titles = titles,
            )
        }
    }
}

private const val CENTS_PER_UNIT = 100
private const val GROUP_SIZE = 3

private val searchSymbols =
    SupportedCurrencies.symbols.values.map { it.foldForSearch() }.sortedByDescending { it.length }

private fun String.removeCurrencySymbol(): String {
    val symbol = searchSymbols.firstOrNull { startsWith(it) } ?: return this
    return removePrefix(symbol)
}

private fun amountTexts(cents: Long): List<String> {
    val absolute = if (cents < 0) -cents else cents
    val units = (absolute / CENTS_PER_UNIT).toString()
    val fraction = (absolute % CENTS_PER_UNIT).toString().padStart(2, '0')
    val grouped = units.reversed().chunked(GROUP_SIZE).joinToString(".").reversed()
    return listOf("$grouped,$fraction", "$units,$fraction")
}

/**
 * The statement of [month] by day, newest first. "To resolve" is [Ledger.toResolve], oldest first, and a [search]
 * looks at every month: today and the past newest first, then the future nearest first, also within "to resolve".
 * Neither is limited to [month].
 * Income and expense filters keep only those types.
 */
fun Ledger.statementDays(
    month: YearMonth,
    filter: StatementFilter,
    search: TransactionSearch? = null,
): List<StatementDay> {
    val base = when {
        filter == StatementFilter.TO_RESOLVE -> toResolve()
        search != null -> transactions
        else -> transactions.filter { it.date.yearMonth == month }
    }
    val kept = base.filter { transaction ->
        val typeMatches = when (filter) {
            StatementFilter.INCOME -> transaction.type == TransactionType.INCOME
            StatementFilter.EXPENSE -> transaction.type == TransactionType.EXPENSE
            else -> true
        }
        typeMatches && (search?.matches(transaction) ?: true)
    }
    val days = kept.groupBy { it.date }
        .map { (date, list) ->
            val newestFirst = compareByDescending<FinancialTransaction> { it.createdAt }.thenBy { it.id }
            StatementDay(date, list.sortedWith(newestFirst))
        }
        .sortedByDescending { it.date }
    return when {
        search != null -> {
            val (future, reached) = days.partition { it.date > today }
            reached + future.asReversed()
        }
        filter == StatementFilter.TO_RESOLVE -> days.asReversed()
        else -> days
    }
}

/**
 * The marked installments that count in [month], newest first, or null when there are none. Only a statement by month
 * has one: "to resolve" and a [search] list the installment on its own date, so they never repeat it. The income and
 * expense filters apply to its type. With [accountId], only the installments of that account.
 */
fun Ledger.statementGroup(
    month: YearMonth,
    filter: StatementFilter,
    search: TransactionSearch? = null,
    accountId: String? = null,
): StatementGroup? {
    if (filter == StatementFilter.TO_RESOLVE || search != null) return null
    val kept = transactions.filter {
        it.onNextStatement && it.countingMonth == month && (accountId == null || it.accountId == accountId) &&
            when (filter) {
                StatementFilter.INCOME -> it.type == TransactionType.INCOME
                StatementFilter.EXPENSE -> it.type == TransactionType.EXPENSE
                else -> true
            }
    }
    if (kept.isEmpty()) return null
    return StatementGroup(month, kept.sortedWith(newestDateFirst))
}

internal val newestDateFirst = compareByDescending<FinancialTransaction> { it.date }
    .thenByDescending { it.createdAt }.thenBy { it.id }

/**
 * The installments of [accountId] that count in [month] ([countingMonth]), paid or not, those left out of the totals
 * included.
 */
fun Ledger.accountMonthInstallments(accountId: String, month: YearMonth): List<FinancialTransaction> =
    transactions.filter { it.accountId == accountId && it.isInstallment && it.countingMonth == month }

/**
 * What the list of [accountId] shows for [month] outside its statement group: the transactions of the account, as
 * origin or destination, that [listedInMonth], newest first.
 */
fun Ledger.accountMonthEntries(accountId: String, month: YearMonth): List<FinancialTransaction> {
    val grouped = statementGroup(month, StatementFilter.ALL, accountId = accountId)?.transactions
        ?.map { it.id }?.toSet().orEmpty()
    return transactions
        .filter {
            (it.accountId == accountId || it.counterAccountId == accountId) && it.listedInMonth(month) &&
                it.id !in grouped
        }
        .sortedWith(newestDateFirst)
}
