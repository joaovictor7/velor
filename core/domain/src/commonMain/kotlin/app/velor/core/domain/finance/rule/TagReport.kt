package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType

data class TagCategoryTotal(val categoryId: String, val cents: Long, val percent: Int, val fraction: Float)

data class TagCurrencyReport(
    val currency: String,
    val spentCents: Long,
    val incomeCents: Long,
    val toPayCents: Long,
    val toReceiveCents: Long,
    val expenseCategories: List<TagCategoryTotal>,
    val incomeCategories: List<TagCategoryTotal>,
) {
    val splitType get() = if (spentCents != 0L || toPayCents != 0L) TransactionType.EXPENSE else TransactionType.INCOME

    val splitCategories get() = if (splitType == TransactionType.EXPENSE) expenseCategories else incomeCategories
}

data class TagReport(
    val currencies: List<TagCurrencyReport>,
    val entries: List<FinancialTransaction>,
    val upcoming: List<FinancialTransaction>,
) {
    val count get() = entries.size + upcoming.size
}

fun Ledger.tagReport(tagId: String, categories: List<Category>): TagReport {
    val tagged = transactions.filter { tagId in it.tagIds }
    val accountCurrencies = accounts.associate { it.id to it.currency }
    val currencies = tagged.map { accountCurrencies[it.accountId] ?: it.currency }.distinct()
        .sortedWith(compareBy({ it != principalCurrency }, { it }))
    val (upcoming, happened) = tagged.partition { it.date > today }
    return TagReport(
        currencies = currencies.map { currencyReport(it, tagged, categories) },
        entries = happened.sortedWith(newestDateFirst),
        upcoming = upcoming.sortedWith(newestDateFirst.reversed()),
    )
}

private fun Ledger.currencyReport(
    currency: String,
    tagged: List<FinancialTransaction>,
    categories: List<Category>,
): TagCurrencyReport {
    val (done, open) = tagged.filter { it.countsInTotals(currency) }.partition { isSettled(it) }
    val expenses = done.filter { it.type == TransactionType.EXPENSE }
    val incomes = done.filter { it.type == TransactionType.INCOME }
    return TagCurrencyReport(
        currency = currency,
        spentCents = expenses.sumOf { -it.amountCents },
        incomeCents = incomes.sumOf { it.amountCents },
        toPayCents = open.filter { it.type == TransactionType.EXPENSE }.sumOf { -it.amountCents },
        toReceiveCents = open.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents },
        expenseCategories = categoryShares(expenses, categories),
        incomeCategories = categoryShares(incomes, categories),
    )
}

private fun categoryShares(entries: List<FinancialTransaction>, categories: List<Category>): List<TagCategoryTotal> {
    val ranked = rankByAmount(totalsByCategory(entries, categories))
    val total = ranked.sumOf { it.second }.coerceAtLeast(1L)
    val percents = roundedShares(ranked.map { it.second })
    return ranked.mapIndexed { index, (id, cents) ->
        TagCategoryTotal(id, cents, percents[index], cents.toFloat() / total)
    }
}
