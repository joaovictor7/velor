package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.rule.selectableForEntry
import kotlinx.datetime.LocalDate

data class QuickEntryAccount(val id: String, val name: String, val sigla: String) {
    override fun toString() = "QuickEntryAccount"
}

data class QuickEntryCategory(val id: String, val name: String, val flow: CategoryFlow, val systemKey: String?)

class QuickEntryContext internal constructor(
    val today: LocalDate,
    val accounts: List<QuickEntryAccount>,
    val categories: List<QuickEntryCategory>,
    internal val history: QuickEntryHistory,
    internal val vocabulary: VocabularyIndex,
    internal val suggestionCandidates: List<SuggestionCandidate> = emptyList(),
) {
    internal val accountPhrases: PhraseIndex<List<String>> = PhraseIndex(accountEntries())

    internal val categoryPhrases: Map<CategoryFlow, PhraseIndex<List<String>>> =
        CategoryFlow.entries.associateWith { flow ->
            val entries = categories.filter { it.flow == flow }.map { phraseWords(it.name) to it.id }
            PhraseIndex(groupIds(entries))
        }

    internal val categoryBySystemKey: Map<String, QuickEntryCategory> =
        categories.mapNotNull { category -> category.systemKey?.let { it to category } }.toMap()

    internal val categoryById: Map<String, QuickEntryCategory> = categories.associateBy { it.id }

    private fun accountEntries(): List<Pair<List<String>, List<String>>> {
        val entries = ArrayList<Pair<List<String>, String>>()
        accounts.forEach { account ->
            entries += phraseWords(account.name) to account.id
            val sigla = phraseWords(account.sigla).singleOrNull()
            if (sigla != null && sigla !in vocabulary.common && !sigla.first().isAsciiDigit()) {
                entries += listOf(sigla) to account.id
            }
        }
        return groupIds(entries)
    }

    private fun groupIds(entries: List<Pair<List<String>, String>>): List<Pair<List<String>, List<String>>> =
        entries.filter { it.first.isNotEmpty() }
            .groupBy({ it.first }, { it.second })
            .map { (words, ids) -> words to ids.distinct() }
}

/**
 * Indexes accounts (only the ones an entry can use), categories and the description history of [transactions] for
 * [InterpretQuickEntryUseCase]. Does the work that must not run on every keystroke: call it when the screen opens
 * or the data changes. The history keeps, per flow, the most recent category and account of each description and of
 * each of its words; balance adjustments, transfers and entries without description or category are left out.
 */
fun buildQuickEntryContext(
    today: LocalDate,
    accounts: List<FinancialAccount>,
    categories: List<Category>,
    transactions: List<FinancialTransaction>,
    vocabulary: QuickEntryVocabulary = PortugueseQuickEntryVocabulary,
): QuickEntryContext {
    val index = VocabularyIndex(vocabulary)
    val selectable = accounts.selectableForEntry().map { QuickEntryAccount(it.id, it.name, it.sigla) }
    val categoryList = categories.map { QuickEntryCategory(it.id, it.name, it.flow, it.systemKey) }
    return QuickEntryContext(
        today = today,
        accounts = selectable,
        categories = categoryList,
        history = buildHistory(transactions, categories, index),
        vocabulary = index,
        suggestionCandidates = buildSuggestionCandidates(
            accounts = selectable,
            categories = categoryList,
            transactions = transactions,
            vocabulary = vocabulary,
        ),
    )
}
