package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

enum class StatementFilter { ALL, TO_RESOLVE, INCOME, EXPENSE }

data class StatementDay(val date: LocalDate, val transactions: List<FinancialTransaction>)

/**
 * Transactions that match a text typed by the person, ignoring case and accents: description, category (the "Outros"
 * shown for a deleted one included), account names and amount. Null for a blank [query].
 */
class TransactionSearch private constructor(
    private val query: String,
    private val amountQuery: String?,
    private val accountNames: Map<String, String>,
    private val categories: List<Category>,
) {
    fun matches(transaction: FinancialTransaction): Boolean =
        transaction.description.foldForSearch().contains(query) ||
            resolveCategory(transaction, categories)?.name?.foldForSearch()?.contains(query) == true ||
            accountNames[transaction.accountId]?.contains(query) == true ||
            transaction.counterAccountId?.let { accountNames[it]?.contains(query) } == true ||
            (amountQuery != null && amountTexts(transaction.amountCents).any { it.contains(amountQuery) })

    companion object {
        operator fun invoke(
            text: String,
            accounts: List<FinancialAccount>,
            categories: List<Category>,
        ): TransactionSearch? {
            val folded = text.trim().foldForSearch()
            if (folded.isEmpty()) return null
            val amount = folded.removePrefix("r$").filterNot { it == ' ' || it == '-' || it == '+' }
            val amountQuery = amount.takeIf {
                it.isNotEmpty() && it.all { char -> char.isDigit() || char == ',' || char == '.' }
            }
            return TransactionSearch(
                query = folded,
                amountQuery = amountQuery,
                accountNames = accounts.associate { it.id to it.name.foldForSearch() },
                categories = categories,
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
