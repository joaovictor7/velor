package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.provider.IdGenerator
import kotlin.time.Instant

/**
 * The category to show for [transaction]: its own, or, when it was deleted, the "Outros" of the same flow.
 * Null for transfers and adjustments, which have no category.
 */
fun resolveCategory(transaction: FinancialTransaction, categories: List<Category>): Category? {
    val flow = transaction.type.entryCategoryFlow() ?: return null
    return categories.firstOrNull { it.id == transaction.categoryId }
        ?: categories.firstOrNull { it.systemKey == DefaultCategory.otherFor(flow).key }
}

/** How many entries use each category; a series counts once in each category it uses. */
fun categoryUseCounts(transactions: List<FinancialTransaction>): Map<String, Int> =
    transactions
        .mapNotNull { entry -> entry.categoryId?.let { it to (entry.seriesId ?: entry.id) } }
        .toSet()
        .groupingBy { (categoryId, _) -> categoryId }
        .eachCount()

/** Default categories ready for `insertMissing`; [nameOf] supplies the display name from the app resources. */
fun defaultCategories(ids: IdGenerator, now: Instant, nameOf: (DefaultCategory) -> String): List<Category> =
    DefaultCategory.entries.map {
        Category(
            id = ids.categoryId(it.key),
            name = nameOf(it).trim(),
            sigla = it.sigla,
            flow = it.flow,
            systemKey = it.key,
            createdAt = now,
            updatedAt = now,
        )
    }
