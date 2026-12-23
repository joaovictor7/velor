package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.foldForSearch
import kotlinx.datetime.LocalDate
import kotlin.math.absoluteValue

internal data class RepeatableEntry(
    val description: String,
    val type: TransactionType,
    val amountCents: Long,
    val counterAmountCents: Long?,
    val currency: String,
    val categoryId: String?,
    val categoryName: String?,
    val accountId: String,
    val accountName: String,
    val counterAccountId: String?,
    val counterAccountName: String?,
    val date: LocalDate,
) {
    override fun toString() = "RepeatableEntry"
}

internal class RepeatCandidate(val entry: RepeatableEntry, val folded: String)

private const val MIN_QUERY_LENGTH = 2
private const val DEFAULT_LIMIT = 2
private val WORD_SEPARATORS = charArrayOf(' ', '\t', '\n', '\r', '\u00A0')

private fun String.foldedWords(): String =
    foldForSearch().split(*WORD_SEPARATORS).filter { it.isNotEmpty() }.joinToString(" ")

private val FinancialTransaction.repeatable get() = type != TransactionType.ADJUSTMENT && description.isNotBlank()

internal fun buildRepeatCandidates(
    accounts: List<QuickEntryAccount>,
    categories: List<QuickEntryCategory>,
    transactions: List<FinancialTransaction>,
    today: LocalDate,
): List<RepeatCandidate> {
    val accountById = accounts.associateBy { it.id }
    val categoryById = categories.associateBy { it.id }
    val seen = HashSet<List<String?>>()
    val result = ArrayList<RepeatCandidate>()
    transactions.asSequence()
        .filter { it.repeatable && it.date <= today }
        .sortedWith(
            compareByDescending<FinancialTransaction> { it.date }.thenByDescending { it.updatedAt }.thenBy { it.id },
        )
        .forEach { transaction ->
            val account = accountById[transaction.accountId] ?: return@forEach
            val transfer = transaction.type == TransactionType.TRANSFER
            val counter = if (transfer) accountById[transaction.counterAccountId] ?: return@forEach else null
            val category = if (transfer) {
                null
            } else {
                categoryById[transaction.categoryId]?.takeIf { it.flow == transaction.type.entryCategoryFlow() }
                    ?: return@forEach
            }
            val folded = transaction.description.foldedWords()
            val group = listOf(folded, transaction.type.name, category?.id, account.id, counter?.id)
            if (!seen.add(group)) return@forEach
            val entry = RepeatableEntry(
                description = transaction.description.trim(),
                type = transaction.type,
                amountCents = transaction.amountCents.absoluteValue,
                counterAmountCents = transaction.counterAmountCents?.takeIf { transfer },
                currency = transaction.currency,
                categoryId = category?.id,
                categoryName = category?.name,
                accountId = account.id,
                accountName = account.name,
                counterAccountId = counter?.id,
                counterAccountName = counter?.name,
                date = transaction.date,
            )
            result += RepeatCandidate(entry, folded)
        }
    return result
}

/**
 * Past entries a person may want to repeat while typing [text] in the description: at most [limit], one per
 * description (ignoring case, accents and extra spaces), type, category, account and, in a transfer, destination
 * account, taking the most recent entry of each group, newest first. An entry matches when its description contains
 * [text], from 2 letters on. Entries dated after today never count. Nothing when [text] has a number (the phrase interpretation takes over), is shorter than
 * that, or the entry cannot be used now (account or category gone, archived or of another flow). Balance adjustments
 * never come.
 */
internal fun findRepeatableEntries(
    text: String,
    context: QuickEntryContext,
    limit: Int = DEFAULT_LIMIT,
): List<RepeatableEntry> {
    val query = text.foldedWords()
    if (query.length < MIN_QUERY_LENGTH || numbersIn(text).isNotEmpty()) return emptyList()
    return context.repeatCandidates.asSequence()
        .filter { it.folded.contains(query) }
        .take(limit)
        .map { it.entry }
        .toList()
}
