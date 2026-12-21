package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.rule.foldForSearch

enum class QuickSuggestionKind { Category, Account, Date, Installments, History }

data class QuickSuggestion(val text: String, val kind: QuickSuggestionKind) {
    override fun toString() = "QuickSuggestion"
}

internal class SuggestionCandidate(
    val text: String,
    val folded: String,
    val kind: QuickSuggestionKind,
    val rank: Int,
)

private const val MIN_PREFIX_LENGTH = 2
private const val MIN_HISTORY_WORD_LENGTH = 3
private const val MIN_NOUN_LENGTH = 5
private const val MAX_HISTORY_DESCRIPTIONS = 300
private const val UNUSED_RANK = Int.MAX_VALUE
private const val DEFAULT_LIMIT = 4

internal fun buildSuggestionCandidates(
    accounts: List<QuickEntryAccount>,
    categories: List<QuickEntryCategory>,
    transactions: List<FinancialTransaction>,
    vocabulary: QuickEntryVocabulary,
): List<SuggestionCandidate> {
    val recent = transactions.sortedWith(
        compareByDescending<FinancialTransaction> { it.updatedAt }.thenByDescending { it.date }.thenBy { it.id },
    )
    val accountRank = HashMap<String, Int>()
    val categoryRank = HashMap<String, Int>()
    recent.forEachIndexed { index, transaction ->
        accountRank.getOrPut(transaction.accountId) { index }
        transaction.categoryId?.let { categoryRank.getOrPut(it) { index } }
    }
    val result = ArrayList<SuggestionCandidate>()
    accounts.forEach { result += candidate(it.name, QuickSuggestionKind.Account, accountRank[it.id]) }
    categories.forEach { result += candidate(it.name, QuickSuggestionKind.Category, categoryRank[it.id]) }
    val dates = vocabulary.today + vocabulary.yesterday + vocabulary.dayBeforeYesterday + vocabulary.tomorrow +
        vocabulary.weekdays.values.flatten()
    dates.filter { it.isSingleWord() }.forEach { result += candidate(it, QuickSuggestionKind.Date, null) }
    vocabulary.installmentNouns.filter { it.isSingleWord() && it.length >= MIN_NOUN_LENGTH }
        .forEach { result += candidate(it, QuickSuggestionKind.Installments, null) }
    recent.asSequence()
        .filter { it.description.isNotBlank() }
        .take(MAX_HISTORY_DESCRIPTIONS)
        .forEachIndexed { index, transaction ->
            lettersRuns(transaction.description).filter { it.length >= MIN_HISTORY_WORD_LENGTH }
                .forEach { result += candidate(it, QuickSuggestionKind.History, index) }
        }
    return result.distinctBy { it.kind to it.folded }
}

private fun candidate(text: String, kind: QuickSuggestionKind, rank: Int?) =
    SuggestionCandidate(text, text.foldForSearch(), kind, rank ?: UNUSED_RANK)

private fun String.isSingleWord() = isNotEmpty() && all { it.isLetter() }

private fun lettersRuns(text: String): List<String> {
    val words = ArrayList<String>()
    val current = StringBuilder()
    for (char in text) {
        if (char.isLetter()) {
            current.append(char)
        } else if (current.isNotEmpty()) {
            words += current.toString()
            current.clear()
        }
    }
    if (current.isNotEmpty()) words += current.toString()
    return words
}

private fun lastWordStart(text: String): Int = text.indexOfLast { it.isWhitespace() } + 1

/**
 * Words that complete the last, still unfinished word of [text]: categories, accounts, dates, installment nouns
 * (only after a number) and words of past descriptions, from 2 letters on, ignoring case and accents. Nothing when the
 * text is empty, ends in a space or the last word is already whole. The order is the most recent use first, then the
 * closest in length.
 */
fun suggestQuickEntry(text: String, context: QuickEntryContext, limit: Int = DEFAULT_LIMIT): List<QuickSuggestion> {
    val start = lastWordStart(text)
    val word = text.substring(start)
    if (word.length < MIN_PREFIX_LENGTH || !word.all { it.isLetter() }) return emptyList()
    val prefix = word.foldForSearch()
    val afterNumber = text.substring(0, start).trimEnd().lastOrNull()?.isDigit() == true
    return context.suggestionCandidates
        .filter { it.folded.length > prefix.length && it.folded.startsWith(prefix) }
        .filter { afterNumber || it.kind != QuickSuggestionKind.Installments }
        .sortedWith(compareBy<SuggestionCandidate> { it.rank }.thenBy { it.folded.length }.thenBy { it.kind.ordinal })
        .distinctBy { it.folded }
        .take(limit)
        .map { QuickSuggestion(it.text, it.kind) }
}

/** Replaces the last word of [text] by [suggestion], adds a space and capitalizes the first letter of the result. */
fun completeLastWord(text: String, suggestion: QuickSuggestion): String =
    (text.substring(0, lastWordStart(text)) + suggestion.text + " ").replaceFirstLetterUpper()

private fun String.replaceFirstLetterUpper() = if (isEmpty()) this else substring(0, 1).uppercase() + substring(1)
