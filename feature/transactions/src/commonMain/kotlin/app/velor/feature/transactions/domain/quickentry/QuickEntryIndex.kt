package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.rule.foldForSearch
import kotlinx.datetime.DayOfWeek

internal fun phraseWords(phrase: String): List<String> =
    tokenize(phrase).filter { it.isWordOrNumber }.map { it.norm }

internal class PhraseMatch<T>(val first: Int, val last: Int, val wordCount: Int, val value: T)

internal class PhraseIndex<T>(entries: List<Pair<List<String>, T>>) {
    private val byFirstWord: Map<String, List<Pair<List<String>, T>>> =
        entries.filter { it.first.isNotEmpty() }.groupBy { it.first.first() }

    fun matchesAt(tokens: List<Token>, consumed: BooleanArray, index: Int): List<PhraseMatch<T>> {
        val token = tokens[index]
        if (consumed[index] || !token.isWordOrNumber) return emptyList()
        val candidates = byFirstWord[token.norm] ?: return emptyList()
        return candidates.mapNotNull { (words, value) ->
            matchEnd(tokens, consumed, index, words)?.let { PhraseMatch(index, it, words.size, value) }
        }
    }

    private fun matchEnd(tokens: List<Token>, consumed: BooleanArray, start: Int, words: List<String>): Int? {
        var position = start
        for (offset in 1 until words.size) {
            var next = position + 1
            if (next < tokens.size && tokens[next].kind == TokenKind.JOINER) next++
            if (next >= tokens.size) return null
            val token = tokens[next]
            if (!token.isWordOrNumber || consumed[next] || token.norm != words[offset]) return null
            position = next
        }
        return position
    }
}

internal class VocabularyIndex(vocabulary: QuickEntryVocabulary) {
    private fun fold(words: List<String>) = words.map { it.foldForSearch() }.toSet()

    val link = fold(vocabulary.linkWords)
    val articles = fold(vocabulary.articles)
    val today = fold(vocabulary.today)
    val yesterday = fold(vocabulary.yesterday)
    val dayBeforeYesterday = fold(vocabulary.dayBeforeYesterday)
    val dayMarkers = fold(vocabulary.dayMarkers)
    val currencyPrefixes = fold(vocabulary.currencyPrefixes)
    val amountSuffixes = fold(vocabulary.amountSuffixes)
    val centsSuffixes = fold(vocabulary.centsSuffixes)
    val installmentMarkers = fold(vocabulary.installmentMarkers)
    val installmentValueLinks = fold(vocabulary.installmentValueLinks)
    val income = fold(vocabulary.incomeWords)
    val transfer = fold(vocabulary.transferWords)
    val origin = fold(vocabulary.originMarkers)
    val destination = fold(vocabulary.destinationMarkers)
    val tomorrow = fold(vocabulary.tomorrow)
    val nonDateFollowers = fold(vocabulary.nonDateFollowers)
    val installmentNouns = fold(vocabulary.installmentNouns)
    val thousand = fold(vocabulary.thousandWords)
    val shorthandThousand = fold(vocabulary.shorthandThousandWords)
    val slangThousand = fold(vocabulary.slangThousandWords)
    val unsupportedMagnitude = fold(vocabulary.unsupportedMagnitudeWords)
    val expense = fold(vocabulary.expenseWords)
    val weakIncome = fold(vocabulary.weakIncomeWords)
    val weakIncomeBlockers = fold(vocabulary.weakIncomeBlockers)
    val generic = fold(vocabulary.genericWords)
    val installmentFillers = fold(vocabulary.installmentFillers)
    val unambiguousInstallmentMarkers = fold(vocabulary.unambiguousInstallmentMarkers)
    val vezesMarkers = fold(vocabulary.vezesMarkers)
    val quantityFollowers = fold(vocabulary.quantityFollowers)
    val receiverMarkers = fold(vocabulary.receiverMarkers)
    val receivedVerbs = fold(vocabulary.receivedVerbs)
    val thirdPartyVerbs = fold(vocabulary.thirdPartyVerbs)
    val typeDoubt = fold(vocabulary.typeDoubtWords)
    val withdraw = fold(vocabulary.withdrawWords)
    val deposit = fold(vocabulary.depositWords)
    val movement = fold(vocabulary.movementWords)
    val negation = fold(vocabulary.negationWords)
    val installmentCues = fold(vocabulary.installmentCues)
    val half = fold(vocabulary.halfWords)
    val multipliers = fold(vocabulary.multiplierMarkers)
    val numberWords: Map<String, Int> = vocabulary.numberWords
        .flatMap { (number, names) -> names.map { it.foldForSearch() to number } }
        .toMap()
    val negatedRightAfter = fold(vocabulary.negatedWords)
    val negatedAfterReceiver = fold(vocabulary.negatedAfterReceiverWords)
    val installmentCueLinks = fold(vocabulary.installmentCueLinks)
    val accountRequiredMoves = fold(vocabulary.accountRequiredMoveWords)
    val negated: Set<String> = expense + income + transfer + withdraw + deposit + movement +
        (receivedVerbs - negatedAfterReceiver)

    private fun phrases(list: List<String>) = PhraseIndex<Unit>(list.map { phraseWords(it) to Unit })

    val dayAfterTomorrow = phrases(vocabulary.dayAfterTomorrow)
    val nextMarkers = phrases(vocabulary.nextMarkers)
    val previousMarkers = phrases(vocabulary.previousMarkers)
    val installmentTails = phrases(vocabulary.installmentTails)
    val abandon = phrases(vocabulary.abandonPhrases)

    val months = PhraseIndex<Int>(
        vocabulary.months.flatMap { (number, names) -> names.map { phraseWords(it) to number } },
    )

    val weekdays = PhraseIndex<DayOfWeek>(
        vocabulary.weekdays.flatMap { (day, aliases) -> aliases.map { phraseWords(it) to day } },
    )

    val keywords = PhraseIndex<String>(
        vocabulary.categoryKeywords.flatMap { (category, words) -> words.map { phraseWords(it) to category.key } },
    )

    val stop: Set<String> = buildSet {
        addAll(link)
        addAll(fold(vocabulary.commonWords))
        listOf(
            today, yesterday, dayBeforeYesterday, dayMarkers, currencyPrefixes, amountSuffixes, centsSuffixes,
            installmentMarkers, income, transfer, origin, destination, tomorrow, thousand, generic, withdraw, deposit,
            movement, negation,
        ).forEach { addAll(it) }
    }

    val common: Set<String> = buildSet {
        addAll(stop)
        (vocabulary.weekdays.values.flatten() + vocabulary.categoryKeywords.values.flatten()).forEach {
            phraseWords(it).singleOrNull()?.let(::add)
        }
    }
}
