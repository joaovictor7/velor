package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.splitInstallments
import kotlinx.datetime.LocalDate

private const val MAX_LEFT_LINK_WORDS = 2
private const val MAX_NEGATION_DISTANCE = 2

internal class ScanResult(val draft: QuickEntryDraft?, val dropInstallments: QuickEntryWarning? = null)

internal class QuickEntryScan(
    val text: String,
    val context: QuickEntryContext,
    val installmentsEnabled: Boolean,
    val hints: QuickEntryHints = QuickEntryHints(),
) {
    val words = context.vocabulary
    val tokens = tokenize(text)
    val consumed = BooleanArray(tokens.size)
    val excluded = BooleanArray(tokens.size)
    val warnings = LinkedHashSet<QuickEntryWarning>()

    var installments: QuickEntryField<QuickEntryInstallments>? = null
    var amount: QuickEntryField<Long>? = null
    var date: QuickEntryField<LocalDate>? = null
    var explicitType: QuickEntryField<TransactionType>? = null
    var account: QuickEntryField<String>? = null
    var counterAccount: QuickEntryField<String>? = null
    var accountBlocked = false
    var expenseForced = false
    var accountRole = QuickEntryAccountRole.UNMARKED

    fun range(first: Int, last: Int): IntRange = tokens[first].start until tokens[last].end

    fun consume(first: Int, last: Int): IntRange {
        for (index in first..last) consumed[index] = true
        var position = first - 1
        var extended = 0
        while (position >= 0 && extended < MAX_LEFT_LINK_WORDS && !consumed[position] && isLinkWord(position) &&
            !isGluedToPrevious(position)
        ) {
            consumed[position] = true
            position--
            extended++
        }
        return range(first, last)
    }

    private fun isGluedToPrevious(index: Int) = index > 0 && tokens[index - 1].end == tokens[index].start

    private fun isLinkWord(index: Int) = tokens[index].kind == TokenKind.WORD && tokens[index].norm in words.link

    fun interpret(extraWarning: QuickEntryWarning? = null): ScanResult {
        if (negatesVerb()) return ScanResult(null)
        recognizeInstallments()
        recognizeDate()
        recognizeAmount()
        warnQuantityMultiplier()
        val amountField = amount ?: when {
            hints.amountKnown -> QuickEntryField(0L, QuickEntryOrigin.DEFAULT)
            QuickEntryWarning.UnsupportedAmount in warnings -> return ScanResult(unreadableDraft())
            else -> return ScanResult(null)
        }
        recognizeAccountsAndType()
        val leftover = leftover()
        val resolved = resolveTypeAndCategory(leftover)
        val type = resolved.type
        val dropReason = installmentsDropReason(amountField.value, type.value, checkSize = !hints.amountKnown)
        if (dropReason != null) return ScanResult(null, dropReason)
        val accountField = account ?: historyAccount(resolved, leftover)
        val description = describe(leftover, resolved.category)
        val dateField = date ?: QuickEntryField(context.today, QuickEntryOrigin.DEFAULT)
        val understoodMore = description != null || date != null || installments != null ||
            accountField != null || type.origin != QuickEntryOrigin.DEFAULT
        if (!understoodMore) return ScanResult(null)
        extraWarning?.let { warnings += it }
        if (leftover.truncated) warnings += QuickEntryWarning.DescriptionTruncated
        return ScanResult(
            QuickEntryDraft(
                amountMagnitudeCents = amountField,
                type = type,
                date = dateField,
                settled = canSettleEntry(dateField.value, context.today),
                installments = installments,
                accountId = accountField,
                counterAccountId = counterAccount,
                categoryId = resolved.category,
                description = description,
                warnings = warnings.toList(),
                accountRole = accountRole,
            ),
        )
    }

    private fun negatesVerb(): Boolean = tokens.indices.any { index ->
        words.abandon.matchesAt(tokens, consumed, index).isNotEmpty() ||
            (isWordAt(index, words.negation) && negatesAfter(index))
    }

    private fun negatesAfter(index: Int): Boolean =
        isWordAt(index + 1, words.negatedRightAfter) ||
            (index + 1..index + MAX_NEGATION_DISTANCE).any { isWordAt(it, words.negated) } ||
            (isWordAt(index + 1, words.receiverMarkers) && isWordAt(index + 2, words.negatedAfterReceiver))

    private fun warnQuantityMultiplier() {
        for (index in 1 until tokens.size - 1) {
            val follows = tokens[index - 1].kind == TokenKind.NUMBER && isWordAt(index, words.multipliers)
            val next = tokens[index + 1]
            if (follows && next.kind == TokenKind.NUMBER && !consumed[index + 1]) {
                warnings += QuickEntryWarning.InstallmentsUnclear
            }
        }
    }

    private fun unreadableDraft() = QuickEntryDraft(
        amountMagnitudeCents = QuickEntryField(0L, QuickEntryOrigin.DEFAULT),
        type = QuickEntryField(TransactionType.EXPENSE, QuickEntryOrigin.DEFAULT),
        date = QuickEntryField(context.today, QuickEntryOrigin.DEFAULT),
        settled = true,
        installments = null,
        accountId = null,
        counterAccountId = null,
        categoryId = null,
        description = null,
        warnings = warnings.toList(),
        applicable = false,
    )

    private fun installmentsDropReason(
        amountCents: Long,
        type: TransactionType,
        checkSize: Boolean,
    ): QuickEntryWarning? {
        val found = installments?.value ?: return null
        if (type != TransactionType.EXPENSE) return QuickEntryWarning.InstallmentsOnlyForExpense
        if (!checkSize) return null
        val total = if (found.mode == QuickInstallmentMode.PER_INSTALLMENT) amountCents * found.count else amountCents
        return if (splitInstallments(total, found.count) is FinanceResult.Failure) {
            QuickEntryWarning.InstallmentAmountTooSmall
        } else {
            null
        }
    }

    private fun historyAccount(resolved: ResolvedEntry, leftover: Leftover): QuickEntryField<String>? {
        if (accountBlocked || resolved.type.value == TransactionType.TRANSFER) return null
        val accountId = resolved.historyHit?.accountId ?: return null
        if (context.accounts.none { it.id == accountId }) return null
        return QuickEntryField(accountId, QuickEntryOrigin.HISTORY, leftover.ranges)
    }
}
