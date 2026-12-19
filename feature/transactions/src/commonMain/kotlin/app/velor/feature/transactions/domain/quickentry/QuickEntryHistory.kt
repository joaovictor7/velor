package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.entryCategoryFlow

internal class HistoryEntry(val categoryId: String, val accountId: String, val rank: Int)

private const val MIN_SIMILAR_WORD_LENGTH = 3

internal fun descriptionKey(tokens: List<Token>) = tokens.filter { it.isWordOrNumber }.joinToString(" ") { it.norm }

internal fun similarityWords(tokens: List<Token>, stop: Set<String>): List<String> =
    tokens.filter { it.kind == TokenKind.WORD && it.norm.length >= MIN_SIMILAR_WORD_LENGTH && it.norm !in stop }
        .map { it.norm }
        .distinct()

class QuickEntryHistory internal constructor(
    private val exact: Map<CategoryFlow, Map<String, HistoryEntry>>,
    private val byWord: Map<CategoryFlow, Map<String, HistoryEntry>>,
) {
    internal fun exact(flow: CategoryFlow, key: String): HistoryEntry? =
        if (key.isEmpty()) null else exact[flow]?.get(key)

    internal fun similar(flow: CategoryFlow, words: List<String>): HistoryEntry? {
        val index = byWord[flow] ?: return null
        val votes = LinkedHashMap<HistoryEntry, Int>()
        words.forEach { word -> index[word]?.let { votes[it] = (votes[it] ?: 0) + 1 } }
        val order = compareByDescending<Map.Entry<HistoryEntry, Int>> { it.value }.thenBy { it.key.rank }
        return votes.entries.sortedWith(order).firstOrNull()?.key
    }

    companion object {
        val EMPTY = QuickEntryHistory(emptyMap(), emptyMap())
    }
}

internal fun buildHistory(
    transactions: List<FinancialTransaction>,
    categories: List<Category>,
    vocabulary: VocabularyIndex,
): QuickEntryHistory {
    val flows = categories.associate { it.id to it.flow }
    val exact = CategoryFlow.entries.associateWith { HashMap<String, HistoryEntry>() }
    val byWord = CategoryFlow.entries.associateWith { HashMap<String, HistoryEntry>() }
    val ordered = transactions
        .filter { it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME }
        .filter { it.description.isNotBlank() && it.categoryId != null }
        .sortedWith(
            compareByDescending<FinancialTransaction> { it.updatedAt }.thenByDescending { it.date }.thenBy { it.id },
        )
    var rank = 0
    for (transaction in ordered) {
        val categoryId = transaction.categoryId ?: continue
        val flow = flows[categoryId] ?: continue
        if (flow != transaction.type.entryCategoryFlow()) continue
        val tokens = tokenize(transaction.description)
        val key = descriptionKey(tokens)
        if (key.isEmpty()) continue
        val entry = HistoryEntry(categoryId, transaction.accountId, rank++)
        exact.getValue(flow).putIfMissing(key, entry)
        similarityWords(tokens, vocabulary.stop).forEach { byWord.getValue(flow).putIfMissing(it, entry) }
    }
    return QuickEntryHistory(exact, byWord)
}

private fun <K, V> MutableMap<K, V>.putIfMissing(key: K, value: V) {
    if (key !in this) this[key] = value
}
