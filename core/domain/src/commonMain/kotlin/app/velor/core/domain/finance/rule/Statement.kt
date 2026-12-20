package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

enum class StatementFilter { ALL, TO_RESOLVE, INCOME, EXPENSE }

data class StatementDay(val date: LocalDate, val transactions: List<FinancialTransaction>)

/** Day total of the statement: the same rule as the month result, so accounts left out of the totals stay out. */
fun Ledger.dayTotal(day: StatementDay): Long? = countedTotal(day.transactions)

/** [dayTotal] of each currency of the day, the principal first and then by code; empty when nothing counts. */
fun Ledger.dayTotals(day: StatementDay): List<CurrencyAmount> = countedTotals(day.transactions)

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
            val amount = folded.removePrefix("r$").filterNot { it == ' ' || it == '-' || it == '+' }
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

private fun amountTexts(cents: Long): List<String> {
    val absolute = if (cents < 0) -cents else cents
    val units = (absolute / CENTS_PER_UNIT).toString()
    val fraction = (absolute % CENTS_PER_UNIT).toString().padStart(2, '0')
    val grouped = units.reversed().chunked(GROUP_SIZE).joinToString(".").reversed()
    return listOf("$grouped,$fraction", "$units,$fraction")
}

/**
 * The statement of [month] by day, newest first. "To resolve" is [Ledger.toResolve] and a [search] looks at every
 * month, so neither is limited to [month]. Income and expense filters keep only those types.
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
    return kept.groupBy { it.date }
        .map { (date, list) ->
            val newestFirst = compareByDescending<FinancialTransaction> { it.createdAt }.thenBy { it.id }
            StatementDay(date, list.sortedWith(newestFirst))
        }
        .sortedByDescending { it.date }
}
