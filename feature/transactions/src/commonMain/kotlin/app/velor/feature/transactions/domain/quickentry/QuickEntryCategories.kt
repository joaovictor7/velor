package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.TransactionType

private const val TIER_WRITTEN = 0
private const val TIER_EXACT = 1
private const val TIER_SIMILAR = 2
private const val TIER_KEYWORD = 3
private const val TRIMMABLE_PUNCTUATION = ",.;:-–—_/\\|+*&=!?"

internal class Leftover(
    val text: String,
    val ranges: List<IntRange>,
    val tokens: List<Token>,
    val truncated: Boolean,
)

internal class ResolvedEntry(
    val type: QuickEntryField<TransactionType>,
    val category: QuickEntryField<String>?,
    val historyHit: HistoryEntry?,
)

private class CategoryChoice(val id: String, val tier: Int, val field: QuickEntryField<String>)

private class FlowResolution(
    val choice: CategoryChoice?,
    val typeChoice: CategoryChoice?,
    val historyHit: HistoryEntry?,
    val ambiguous: Boolean,
)

private fun QuickEntryScan.isEdgeNoise(token: Token) = when (token.kind) {
    TokenKind.PUNCT -> token.norm[0] in TRIMMABLE_PUNCTUATION
    TokenKind.JOINER, TokenKind.CURRENCY -> true
    TokenKind.WORD -> token.norm in words.link
    TokenKind.NUMBER -> false
}

internal fun QuickEntryScan.leftover(): Leftover {
    val indexes = tokens.indices.filter { !consumed[it] }
    var from = 0
    var to = indexes.lastIndex
    while (from <= to && isEdgeNoise(tokens[indexes[from]])) from++
    while (to >= from && isEdgeNoise(tokens[indexes[to]])) to--
    val builder = StringBuilder()
    val ranges = ArrayList<IntRange>()
    val kept = ArrayList<Token>()
    var previous: Token? = null
    for (position in from..to) {
        val token = tokens[indexes[position]]
        if (previous != null && token.start != previous.end) builder.append(' ')
        builder.append(text, token.start, token.end)
        ranges += token.start until token.end
        kept += token
        previous = token
    }
    var description = builder.toString()
    val truncated = description.length > FinanceLimits.DESCRIPTION_MAX_LENGTH
    if (truncated) {
        description = description.take(FinanceLimits.DESCRIPTION_MAX_LENGTH)
        if (description.last().isHighSurrogate()) description = description.dropLast(1)
        description = description.trimEnd()
    }
    val firstUpper = description.replaceFirstChar { it.uppercaseChar() }
    return Leftover(firstUpper, ranges, kept, truncated)
}

internal fun QuickEntryScan.describe(
    leftover: Leftover,
    category: QuickEntryField<String>?,
): QuickEntryField<String>? {
    if (leftover.text.any { it.isLetter() }) {
        return QuickEntryField(leftover.text, QuickEntryOrigin.WRITTEN, leftover.ranges)
    }
    val named = category?.let { context.categoryById[it.value] }
        ?: return leftover.text.takeIf { it.isNotBlank() }
            ?.let { QuickEntryField(it, QuickEntryOrigin.WRITTEN, leftover.ranges) }
    return QuickEntryField(named.name, category.origin, category.ranges)
}

internal fun QuickEntryScan.resolveTypeAndCategory(leftover: Leftover): ResolvedEntry {
    val explicit = explicitType
    if (explicit?.value == TransactionType.TRANSFER) return ResolvedEntry(explicit, null, null)
    if (explicit != null) return finish(explicit, resolveFlow(CategoryFlow.INCOME, leftover))
    if (expenseForced) {
        val expense = QuickEntryField(TransactionType.EXPENSE, QuickEntryOrigin.DEFAULT)
        return finish(expense, resolveFlow(CategoryFlow.EXPENSE, leftover))
    }
    val expense = resolveFlow(CategoryFlow.EXPENSE, leftover)
    val income = resolveFlow(CategoryFlow.INCOME, leftover)
    val incomeChoice = income.typeChoice
    val expenseTier = expense.typeChoice?.tier ?: Int.MAX_VALUE
    if (incomeChoice != null && incomeChoice.tier < expenseTier) {
        val type = QuickEntryField(TransactionType.INCOME, incomeChoice.field.origin, incomeChoice.field.ranges)
        return finish(type, income)
    }
    if (expense.choice == null && income.choice == null && leftoverIsGeneric(leftover)) {
        warnings += QuickEntryWarning.AmbiguousType
    }
    return finish(QuickEntryField(TransactionType.EXPENSE, QuickEntryOrigin.DEFAULT), expense)
}

private fun QuickEntryScan.leftoverIsGeneric(leftover: Leftover): Boolean {
    val kept = leftover.tokens.filter { it.kind == TokenKind.WORD && it.norm !in words.link }
    return kept.isNotEmpty() && kept.all { it.norm in words.generic }
}

private fun QuickEntryScan.finish(
    type: QuickEntryField<TransactionType>,
    resolution: FlowResolution,
): ResolvedEntry {
    if (resolution.choice == null && resolution.ambiguous) warnings += QuickEntryWarning.AmbiguousCategory
    return ResolvedEntry(type, resolution.choice?.field, resolution.historyHit)
}

private fun QuickEntryScan.resolveFlow(flow: CategoryFlow, leftover: Leftover): FlowResolution {
    val exactHit = context.history.exact(flow, descriptionKey(leftover.tokens))
    val similarHit = if (exactHit == null) {
        context.history.similar(flow, similarityWords(leftover.tokens, words.stop))
    } else {
        null
    }
    val written = writtenCategory(flow)
    val keyword = keywordCategory(flow)
    val typeChoice = written.first
        ?: exactHit?.let { historyChoice(it, TIER_EXACT, leftover) }
        ?: keyword.first
    val choice = written.first
        ?: exactHit?.let { historyChoice(it, TIER_EXACT, leftover) }
        ?: similarHit?.let { historyChoice(it, TIER_SIMILAR, leftover) }
        ?: keyword.first
    return FlowResolution(choice, typeChoice, exactHit ?: similarHit, written.second || keyword.second)
}

private fun historyChoice(entry: HistoryEntry, tier: Int, leftover: Leftover) =
    CategoryChoice(entry.categoryId, tier, field(entry.categoryId, QuickEntryOrigin.HISTORY, leftover.ranges))

private fun field(id: String, origin: QuickEntryOrigin, ranges: List<IntRange>) = QuickEntryField(id, origin, ranges)

private fun QuickEntryScan.writtenCategory(flow: CategoryFlow): Pair<CategoryChoice?, Boolean> {
    val index = context.categoryPhrases.getValue(flow)
    val best = tokens.indices.flatMap { index.matchesAt(tokens, consumed, it) }
        .sortedWith(compareByDescending<PhraseMatch<List<String>>> { it.wordCount }.thenBy { it.first })
        .firstOrNull() ?: return null to false
    if (best.value.size != 1) return null to true
    val id = best.value.single()
    val ranges = listOf(range(best.first, best.last))
    return CategoryChoice(id, TIER_WRITTEN, field(id, QuickEntryOrigin.WRITTEN, ranges)) to false
}

private fun QuickEntryScan.keywordCategory(flow: CategoryFlow): Pair<CategoryChoice?, Boolean> {
    val found = LinkedHashMap<String, IntRange>()
    for (index in tokens.indices) {
        for (match in words.keywords.matchesAt(tokens, consumed, index)) {
            val category = context.categoryBySystemKey[match.value]?.takeIf { it.flow == flow } ?: continue
            if (category.id !in found) found[category.id] = range(match.first, match.last)
        }
    }
    if (found.size > 1) return null to true
    val (id, range) = found.entries.firstOrNull() ?: return null to false
    return CategoryChoice(id, TIER_KEYWORD, field(id, QuickEntryOrigin.KEYWORD, listOf(range))) to false
}
