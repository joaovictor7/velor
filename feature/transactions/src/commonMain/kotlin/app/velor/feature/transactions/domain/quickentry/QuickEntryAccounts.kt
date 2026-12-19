package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType

private enum class AccountMarker { NONE, ORIGIN, DESTINATION }

private const val MAX_MARKER_DISTANCE = 2

internal class AccountOccurrence(val first: Int, val last: Int, val wordCount: Int, val ids: List<String>)

internal fun QuickEntryScan.accountOccurrences(): List<AccountOccurrence> {
    val matches = ArrayList<PhraseMatch<List<String>>>()
    for (index in tokens.indices) matches += context.accountPhrases.matchesAt(tokens, consumed, index)
    val longestFirst = matches.sortedWith(
        compareByDescending<PhraseMatch<List<String>>> { it.wordCount }
            .thenByDescending { tokens[it.last].end - tokens[it.first].start }
            .thenBy { it.first },
    )
    val taken = ArrayList<PhraseMatch<List<String>>>()
    for (match in longestFirst) {
        if (taken.none { match.first <= it.last && it.first <= match.last }) taken += match
    }
    val covered = BooleanArray(tokens.size)
    taken.forEach { for (index in it.first..it.last) covered[index] = true }
    return taken.filterNot { it.first == it.last && isCommonWordUse(it.last, covered) }
        .sortedBy { it.first }
        .map { AccountOccurrence(it.first, it.last, it.wordCount, it.value) }
}

private fun QuickEntryScan.isCommonWordUse(index: Int, covered: BooleanArray): Boolean {
    val following = index + 2
    return isWordAt(index + 1, words.origin) && following < tokens.size && !covered[following] &&
        tokens[following].kind == TokenKind.WORD
}

internal fun QuickEntryScan.accountCoverage(): BooleanArray {
    val covered = BooleanArray(tokens.size)
    accountOccurrences().forEach { for (index in it.first..it.last) covered[index] = true }
    return covered
}

private fun QuickEntryScan.markerOf(occurrence: AccountOccurrence): AccountMarker {
    var position = occurrence.first - 1
    var steps = 0
    while (position >= 0 && steps < MAX_MARKER_DISTANCE && tokens[position].kind == TokenKind.WORD) {
        val norm = tokens[position].norm
        when {
            norm in words.origin -> return AccountMarker.ORIGIN
            norm in words.destination -> return AccountMarker.DESTINATION
            norm !in words.articles -> return AccountMarker.NONE
        }
        position--
        steps++
    }
    return AccountMarker.NONE
}

private fun QuickEntryScan.isWeakIncomeBeforeLink(index: Int) =
    tokens[index].norm in words.weakIncome && isWordAt(index + 1, words.weakIncomeBlockers)

private fun QuickEntryScan.wordIndexes(set: Set<String>) =
    tokens.indices.filter { !consumed[it] && tokens[it].kind == TokenKind.WORD && tokens[it].norm in set }

internal fun QuickEntryScan.recognizeAccountsAndType() {
    val occurrences = accountOccurrences()
    val ambiguous = occurrences.any { it.ids.size != 1 }
    val ids = occurrences.filter { it.ids.size == 1 }.map { it.ids.single() }.distinct()
    val markers = ids.map { id -> markerOf(occurrences.first { it.ids == listOf(id) }) }
    val isPair = ids.size == 2 && !ambiguous
    val isPattern = isPair && setOf(markers[0], markers[1]) == setOf(AccountMarker.ORIGIN, AccountMarker.DESTINATION)
    val transferWords = wordIndexes(words.transfer)
    val noAccount = occurrences.isEmpty()
    val namedMoves = wordIndexes(words.withdraw + words.deposit)
    val movesWithAccount = namedMoves.filterNot { noAccount && tokens[it].norm in words.accountRequiredMoves }
    val withdrawWords = wordIndexes(words.withdraw).filter { it in movesWithAccount }
    val depositWords = wordIndexes(words.deposit).filter { it in movesWithAccount }
    val movementWords = wordIndexes(words.movement)
    val receivedWords = receivedAfterReceiver()
    val incomeWords = (wordIndexes(words.income).filterNot { isWeakIncomeBeforeLink(it) } + receivedWords).sorted()
    val expenseWords = wordIndexes(words.expense)
    val strongMoves = withdrawWords + depositWords
    val wantsTransfer = transferWords.isNotEmpty() || isPattern || strongMoves.isNotEmpty() ||
        (movementWords.isNotEmpty() && isPair)
    val droppedMoves = movesWithAccount.size < namedMoves.size
    if (droppedMoves && !wantsTransfer && incomeWords.isEmpty() && expenseWords.isEmpty()) {
        warnings += QuickEntryWarning.AmbiguousType
    }
    if (wantsTransfer && incomeWords.isNotEmpty()) warnings += QuickEntryWarning.AmbiguousType
    when {
        wantsTransfer && incomeWords.isNotEmpty() -> assignSingleAccount(occurrences, ids, ambiguous)
        wantsTransfer && isPair ->
            assignTransfer(occurrences, ids, markers, transferWords + strongMoves + movementWords)
        strongMoves.isNotEmpty() && !ambiguous && transferWords.isEmpty() ->
            assignMovement(occurrences, ids, withdrawWords, depositWords)
        wantsTransfer -> {
            warnings += QuickEntryWarning.TransferNeedsTwoAccounts
            accountBlocked = true
        }
        incomeWords.isNotEmpty() && expenseWords.isNotEmpty() -> {
            warnings += QuickEntryWarning.AmbiguousType
            assignSingleAccount(occurrences, ids, ambiguous)
        }
        else -> {
            expenseForced = expenseWords.isNotEmpty()
            if (incomeWords.isNotEmpty()) {
                val ranges = incomeWords.map { consume(if (it in receivedWords) it - 1 else it, it) }
                explicitType = QuickEntryField(TransactionType.INCOME, QuickEntryOrigin.WRITTEN, ranges)
            } else if (expenseWords.isEmpty() && hasTypeDoubt(movementWords, ids)) {
                warnings += QuickEntryWarning.AmbiguousType
            }
            assignSingleAccount(occurrences, ids, ambiguous)
        }
    }
}

private fun QuickEntryScan.hasTypeDoubt(movementWords: List<Int>, ids: List<String>): Boolean =
    wordIndexes(words.typeDoubt).isNotEmpty() || wordIndexes(words.thirdPartyVerbs).isNotEmpty() ||
        (movementWords.isNotEmpty() && ids.size == 1)

private fun QuickEntryScan.receivedAfterReceiver(): List<Int> = tokens.indices.filter { index ->
    index > 0 && isWordAt(index, words.receivedVerbs) && isWordAt(index - 1, words.receiverMarkers)
}

private fun QuickEntryScan.assignMovement(
    occurrences: List<AccountOccurrence>,
    ids: List<String>,
    withdrawWords: List<Int>,
    depositWords: List<Int>,
) {
    val ranges = (withdrawWords + depositWords).map { consume(it, it) }
    warnings += QuickEntryWarning.TransferNeedsTwoAccounts
    explicitType = QuickEntryField(TransactionType.TRANSFER, QuickEntryOrigin.WRITTEN, ranges)
    val single = ids.singleOrNull() ?: return
    when {
        withdrawWords.isNotEmpty() && depositWords.isEmpty() -> account = fieldOf(single, occurrences)
        depositWords.isNotEmpty() && withdrawWords.isEmpty() -> counterAccount = fieldOf(single, occurrences)
        else -> accountBlocked = true
    }
}

private fun QuickEntryScan.assignSingleAccount(
    occurrences: List<AccountOccurrence>,
    ids: List<String>,
    ambiguous: Boolean,
) {
    if (ambiguous || ids.size > 1) {
        warnings += QuickEntryWarning.AmbiguousAccount
        accountBlocked = true
    } else if (ids.size == 1) {
        account = fieldOf(ids.single(), occurrences)
        accountRole = when (markerOf(occurrences.first { it.ids == ids })) {
            AccountMarker.ORIGIN -> QuickEntryAccountRole.ORIGIN
            AccountMarker.DESTINATION -> QuickEntryAccountRole.DESTINATION
            AccountMarker.NONE -> QuickEntryAccountRole.UNMARKED
        }
    }
}

private fun QuickEntryScan.fieldOf(id: String, occurrences: List<AccountOccurrence>): QuickEntryField<String> {
    val ranges = occurrences.filter { it.ids == listOf(id) }.map { consume(it.first, it.last) }
    return QuickEntryField(id, QuickEntryOrigin.WRITTEN, ranges)
}

private fun QuickEntryScan.assignTransfer(
    occurrences: List<AccountOccurrence>,
    ids: List<String>,
    markers: List<AccountMarker>,
    transferWords: List<Int>,
) {
    val first = markers[0]
    val second = markers[1]
    val originFirst = when {
        first == AccountMarker.ORIGIN && second != AccountMarker.ORIGIN -> true
        second == AccountMarker.ORIGIN && first != AccountMarker.ORIGIN -> false
        second == AccountMarker.DESTINATION && first != AccountMarker.DESTINATION -> true
        first == AccountMarker.DESTINATION && second != AccountMarker.DESTINATION -> false
        else -> null
    }
    val wordRanges = transferWords.map { consume(it, it) }
    var typeRanges = wordRanges
    if (originFirst == null) {
        warnings += QuickEntryWarning.TransferDirectionUnclear
        accountBlocked = true
    } else {
        val origin = if (originFirst) ids[0] else ids[1]
        val destination = if (originFirst) ids[1] else ids[0]
        account = fieldOf(origin, occurrences)
        counterAccount = fieldOf(destination, occurrences)
        if (typeRanges.isEmpty()) typeRanges = account.orEmptyRanges() + counterAccount.orEmptyRanges()
    }
    explicitType = QuickEntryField(TransactionType.TRANSFER, QuickEntryOrigin.WRITTEN, typeRanges)
}

private fun QuickEntryField<String>?.orEmptyRanges(): List<IntRange> = this?.ranges ?: emptyList()
