package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.provider.IdGenerator
import kotlin.time.Instant

/** True when another category (any flow) already uses [sigla]; the screen blocks it, the database tolerates it. */
fun hasSiglaConflict(sigla: String, categories: List<Category>, ignoreId: String? = null): Boolean =
    categories.any { it.id != ignoreId && it.sigla.equals(sigla.trim(), ignoreCase = true) }

/**
 * Two letters or digits for a new category: the initials of the first two words, or the first two characters of a
 * single word. Emoji, symbols and punctuation are never used.
 */
fun suggestedSigla(name: String): String {
    val words = name.split(' ').map { word -> word.filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
    val letters = when {
        words.size > 1 -> "${words[0].first()}${words[1].first()}"
        else -> words.firstOrNull().orEmpty().take(2)
    }
    return letters.uppercase()
}

/**
 * The category to show for [transaction]: its own, or, when it was deleted, the "Outros" of the same flow.
 * Null for transfers and adjustments, which have no category.
 */
fun resolveCategory(transaction: FinancialTransaction, categories: List<Category>): Category? {
    val flow = when (transaction.type) {
        TransactionType.EXPENSE -> CategoryFlow.EXPENSE
        TransactionType.INCOME -> CategoryFlow.INCOME
        else -> return null
    }
    return categories.firstOrNull { it.id == transaction.categoryId }
        ?: categories.firstOrNull { it.systemKey == DefaultCategory.otherFor(flow).key }
}

/** Default categories ready for `insertMissing`; [nameOf] supplies the display name from the app resources. */
fun defaultCategories(ids: IdGenerator, now: Instant, nameOf: (DefaultCategory) -> String): List<Category> =
    DefaultCategory.entries.map {
        Category(
            id = ids.categoryId(it.key),
            name = nameOf(it),
            sigla = it.sigla,
            flow = it.flow,
            systemKey = it.key,
            createdAt = now,
            updatedAt = now,
        )
    }
