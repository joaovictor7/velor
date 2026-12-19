package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinanceLimits

internal const val NOT_AMOUNT = -1L
internal const val AMOUNT_TOO_LARGE = -2L

private const val CENTS_PER_UNIT = 100L
private const val GROUP_SIZE = 3
private const val MAX_FIRST_GROUP = 3
private const val THOUSAND = 1_000L
private const val JOINING_WORD = "e"
private const val HALF_THOUSAND_CENTS = 50_000L
private const val TENS_STEP = 10
private const val SLANG_THOUSAND_LIMIT_CENTS = 1_000L
private const val COMPOUND_COUNT_LAST_OFFSET = 2

private fun digitsToLong(digits: String, cap: Long): Long? {
    var value = 0L
    for (digit in digits) {
        value = value * 10 + (digit - '0')
        if (value > cap) return null
    }
    return value
}

private fun isGroupedByThousands(text: String): Boolean {
    val groups = text.split('.')
    if (groups.any { it.isEmpty() || !it.all(Char::isAsciiDigit) }) return false
    if (groups.size == 1) return true
    return groups.first().length <= MAX_FIRST_GROUP && groups.drop(1).all { it.length == GROUP_SIZE }
}

internal fun parseAmountCents(norm: String): Long {
    if (norm.any { it == '/' || it == ':' }) return NOT_AMOUNT
    val commas = norm.count { it == ',' }
    val dots = norm.count { it == '.' }
    val integerText: String
    val decimalText: String
    when {
        commas > 1 -> return NOT_AMOUNT
        commas == 1 -> {
            val comma = norm.indexOf(',')
            integerText = norm.substring(0, comma)
            decimalText = norm.substring(comma + 1)
            if (decimalText.length !in 1..2 || !isGroupedByThousands(integerText)) return NOT_AMOUNT
        }
        dots == 0 -> {
            integerText = norm
            decimalText = ""
        }
        else -> {
            val lastDot = norm.lastIndexOf('.')
            val after = norm.substring(lastDot + 1)
            if (dots == 1 && after.length in 1..2) {
                integerText = norm.substring(0, lastDot)
                decimalText = after
            } else if (isGroupedByThousands(norm)) {
                integerText = norm
                decimalText = ""
            } else {
                return NOT_AMOUNT
            }
        }
    }
    val units = digitsToLong(integerText.replace(".", ""), FinanceLimits.MAX_AMOUNT_CENTS / CENTS_PER_UNIT)
        ?: return AMOUNT_TOO_LARGE
    return units * CENTS_PER_UNIT + decimalText.padEnd(2, '0').toLong()
}

internal fun parseWholeCents(norm: String): Long {
    if (norm.isEmpty() || !norm.all(Char::isAsciiDigit)) return NOT_AMOUNT
    return digitsToLong(norm, FinanceLimits.MAX_AMOUNT_CENTS) ?: AMOUNT_TOO_LARGE
}

private class AmountCandidate(
    val first: Int,
    val last: Int,
    val cents: Long,
    val marked: Boolean,
    val shorthand: Boolean = false,
    val doubtful: Boolean = false,
)

internal fun QuickEntryScan.recognizeInstallments() {
    var index = 0
    while (index < tokens.size) {
        if (!consumed[index] && isCountToken(index)) {
            val last = if (compoundCount(index) != null) index + COMPOUND_COUNT_LAST_OFFSET else index
            val marker = tokens.getOrNull(last + 1)
            val hasMarker = marker != null && marker.kind == TokenKind.WORD && !consumed[last + 1] &&
                marker.norm in words.installmentMarkers
            if (hasMarker) readInstallmentMark(index, last) else readCuedInstallments(index, last)
            index = last
        } else if (isUnknownCountBeforeVezes(index)) {
            warnings += QuickEntryWarning.InstallmentsUnclear
        }
        index++
    }
}

private fun QuickEntryScan.isUnknownCountBeforeVezes(index: Int): Boolean {
    val token = tokens[index]
    return token.kind == TokenKind.WORD && !consumed[index] && token.norm !in words.stop &&
        token.norm !in words.numberWords && isWordAt(index + 1, words.vezesMarkers) &&
        tokens.indices.any { tokens[it].kind == TokenKind.NUMBER && !consumed[it] && !excluded[it] }
}

private fun QuickEntryScan.compoundCount(index: Int): Int? {
    val token = tokens[index]
    if (token.kind != TokenKind.WORD) return null
    val tens = words.numberWords[token.norm]?.takeIf { it >= TENS_STEP * 2 && it % TENS_STEP == 0 } ?: return null
    if (!isWordAt(index + 1, setOf(JOINING_WORD))) return null
    val unit = tokens.getOrNull(index + 2)?.takeIf { it.kind == TokenKind.WORD && !consumed[index + 2] } ?: return null
    val value = words.numberWords[unit.norm]?.takeIf { it < TENS_STEP } ?: return null
    return tens + value
}

private fun QuickEntryScan.isCountToken(index: Int): Boolean {
    val token = tokens[index]
    return when (token.kind) {
        TokenKind.NUMBER -> token.norm.all(Char::isAsciiDigit)
        TokenKind.WORD -> token.norm in words.numberWords
        else -> false
    }
}

private fun QuickEntryScan.countAt(index: Int): Int? =
    tokens[index].norm.toIntOrNull() ?: compoundCount(index) ?: words.numberWords[tokens[index].norm]

private fun QuickEntryScan.cueBefore(index: Int, requireLink: Boolean = false): Int? {
    var position = index - 1
    val linked = position >= 0 && isWordAt(position, words.link)
    if (requireLink && !(linked && isWordAt(position, words.installmentCueLinks))) return null
    if (linked) position--
    return position.takeIf { it >= 0 && isWordAt(it, words.installmentCues) }
}

private fun QuickEntryScan.readCuedInstallments(index: Int, last: Int) {
    val cue = cueBefore(index, requireLink = true) ?: return
    val next = tokens.getOrNull(last + 1)
    val closed = next == null || next.kind != TokenKind.WORD || next.norm in words.link
    if (!closed) return
    val count = countAt(index) ?: return
    if (count !in FinanceLimits.INSTALLMENTS_MIN..FinanceLimits.INSTALLMENTS_MAX) {
        warnings += QuickEntryWarning.InvalidInstallments
        return
    }
    if (!installmentsEnabled || installments != null) return
    val range = consume(cue, last)
    installments = QuickEntryField(
        QuickEntryInstallments(count, QuickInstallmentMode.TOTAL),
        QuickEntryOrigin.WRITTEN,
        listOf(range),
    )
}

private fun QuickEntryScan.readInstallmentMark(first: Int, last: Int) {
    val count = countAt(first)
    if (count == null || count !in FinanceLimits.INSTALLMENTS_MIN..FinanceLimits.INSTALLMENTS_MAX) {
        excluded[first] = true
        warnings += QuickEntryWarning.InvalidInstallments
        return
    }
    if (!installmentsEnabled || installments != null) {
        excluded[first] = true
        return
    }
    val cue = cueBefore(first)
    if (cue == null && looksLikeQuantity(first, last)) {
        excluded[first] = true
        warnings += QuickEntryWarning.InstallmentsUnclear
        return
    }
    val start = cue ?: first
    val perInstallment = readPerInstallmentValue(last)
    if (perInstallment == null) {
        if (tokens[last + 1].norm in words.multipliers && isAmountAhead(last + 2)) {
            warnings += QuickEntryWarning.InstallmentValueUnclear
        }
        val range = consume(start, last + 1)
        installments = QuickEntryField(
            QuickEntryInstallments(count, QuickInstallmentMode.TOTAL),
            QuickEntryOrigin.WRITTEN,
            listOf(range),
        )
        return
    }
    if (hints.amountKnown) {
        warnings += QuickEntryWarning.InstallmentValueNotApplied
        excluded[perInstallment.valueIndex] = true
        return
    }
    if (perInstallment.cents * count > FinanceLimits.MAX_AMOUNT_CENTS) {
        excluded[first] = true
        excluded[perInstallment.valueIndex] = true
        warnings += QuickEntryWarning.AmountTooLarge
        return
    }
    val range = consume(start, perInstallment.markerEnd)
    installments = QuickEntryField(
        QuickEntryInstallments(count, QuickInstallmentMode.PER_INSTALLMENT),
        QuickEntryOrigin.WRITTEN,
        listOf(range),
    )
    val valueRange = consume(perInstallment.first, perInstallment.last)
    val tail = perInstallment.tail?.let { consume(it.first, it.last) }
    amount = QuickEntryField(perInstallment.cents, QuickEntryOrigin.WRITTEN, listOfNotNull(valueRange, tail))
}

private fun QuickEntryScan.isAmountAhead(from: Int): Boolean {
    val index = if (isCurrencyPrefix(from)) from + 1 else from
    val token = tokens.getOrNull(index) ?: return false
    return token.kind == TokenKind.NUMBER && !consumed[index] && parseAmountCents(token.norm) > 0
}

private fun QuickEntryScan.looksLikeQuantity(first: Int, last: Int): Boolean {
    val marker = tokens[last + 1]
    if (marker.norm in words.unambiguousInstallmentMarkers) return false
    val next = tokens.getOrNull(last + 2) ?: return false
    if (next.kind != TokenKind.WORD || consumed[last + 2]) return false
    val norm = next.norm
    if (norm in words.installmentValueLinks || norm in words.installmentFillers) return false
    if (marker.norm in words.vezesMarkers && norm in words.quantityFollowers) return true
    val atStart = (0 until first).all { tokens[it].kind == TokenKind.PUNCT }
    return atStart && norm !in words.link && !accountCoverage()[last + 2]
}

private class PerInstallmentValue(
    val first: Int,
    val last: Int,
    val valueIndex: Int,
    val cents: Long,
    val markerEnd: Int,
    val tail: PhraseMatch<Unit>?,
)

internal fun QuickEntryScan.isWordAt(index: Int, set: Set<String>): Boolean {
    val token = tokens.getOrNull(index) ?: return false
    return token.kind == TokenKind.WORD && !consumed[index] && token.norm in set
}

private fun QuickEntryScan.readPerInstallmentValue(markIndex: Int): PerInstallmentValue? {
    var cursor = markIndex + 2
    while (isWordAt(cursor, words.installmentFillers)) cursor++
    val linked = isWordAt(cursor, words.installmentValueLinks)
    val markerEnd = if (linked) cursor else markIndex + 1
    val valueStart = if (linked) cursor + 1 else markIndex + 2
    var valueIndex = valueStart
    if (isCurrencyPrefix(valueIndex)) valueIndex++
    val number = tokens.getOrNull(valueIndex) ?: return null
    if (number.kind != TokenKind.NUMBER || consumed[valueIndex]) return null
    var cents = parseAmountCents(number.norm)
    if (cents <= 0) return null
    var last = valueIndex
    if (isSlangReais(last + 1, cents)) {
        last++
        warnings += QuickEntryWarning.AmbiguousAmount
    } else if (isWordAt(last + 1, words.thousand)) {
        if (cents > FinanceLimits.MAX_AMOUNT_CENTS / THOUSAND) return null
        cents *= THOUSAND
        last++
        if (isWordAt(last + 1, words.amountSuffixes)) last++
    } else if (isWordAt(last + 1, words.amountSuffixes)) {
        last++
    }
    var tail: PhraseMatch<Unit>? = null
    if (!linked) {
        tail = if (last + 1 in tokens.indices) {
            words.installmentTails.matchesAt(tokens, consumed, last + 1).firstOrNull()
        } else {
            null
        }
        if (tail == null) return null
    }
    return PerInstallmentValue(valueStart, last, valueIndex, cents, markerEnd, tail)
}

private fun QuickEntryScan.isSlangReais(index: Int, cents: Long) =
    cents >= SLANG_THOUSAND_LIMIT_CENTS && isWordAt(index, words.slangThousand)

private fun QuickEntryScan.isCurrencyPrefix(index: Int): Boolean {
    val token = tokens.getOrNull(index) ?: return false
    return !consumed[index] && (token.kind == TokenKind.CURRENCY ||
        (token.kind == TokenKind.WORD && token.norm in words.currencyPrefixes))
}

internal fun QuickEntryScan.recognizeAmount() {
    if (amount != null || hints.amountKnown) return
    val covered = accountCoverage()
    val candidates = ArrayList<AmountCandidate>()
    for (index in tokens.indices) {
        val token = tokens[index]
        if (token.kind != TokenKind.NUMBER || consumed[index] || excluded[index] || covered[index]) continue
        if (token.norm in hints.ignoredNumbers) continue
        val next = tokens.getOrNull(index + 1)?.takeIf { it.kind == TokenKind.WORD && !consumed[index + 1] }
        val slangReais = next != null && isSlangReais(index + 1, parseAmountCents(token.norm))
        val thousand = next != null && next.norm in words.thousand && !slangReais
        val extra = if (thousand) thousandExtra(index) else null
        if ((next != null && next.norm in words.unsupportedMagnitude) ||
            (thousand && extra == null && continuesAfterThousand(index))
        ) {
            rejectMagnitude(index)
            continue
        }
        val centsSuffix = next != null && next.norm in words.centsSuffixes
        val amountSuffix = next != null && (next.norm in words.amountSuffixes || slangReais)
        val glued = next != null && next.start == token.end && !centsSuffix && !amountSuffix && !thousand
        if (glued) continue
        var cents = if (centsSuffix) parseWholeCents(token.norm) else parseAmountCents(token.norm)
        if (thousand && cents > 0) {
            cents = if (cents > FinanceLimits.MAX_AMOUNT_CENTS / THOUSAND) AMOUNT_TOO_LARGE else cents * THOUSAND
            if (cents > 0 && extra != null) cents += extra.cents
        }
        if (cents == AMOUNT_TOO_LARGE) warnings += QuickEntryWarning.AmountTooLarge
        if (cents <= 0) continue
        val prefixed = isCurrencyPrefix(index - 1)
        val thousandEnd = extra?.last ?: (index + 1)
        val reaisAfterThousand = thousand && isWordAt(thousandEnd + 1, words.amountSuffixes)
        candidates += AmountCandidate(
            first = if (prefixed) index - 1 else index,
            last = when {
                reaisAfterThousand -> thousandEnd + 1
                thousand -> thousandEnd
                centsSuffix || amountSuffix -> index + 1
                else -> index
            },
            cents = cents,
            marked = prefixed || centsSuffix || amountSuffix || thousand,
            shorthand = thousand && next != null && next.norm in words.shorthandThousand,
            doubtful = slangReais,
        )
    }
    val marked = candidates.filter { it.marked }
    val pool = when {
        QuickEntryWarning.UnsupportedAmount in warnings -> marked
        marked.none { !it.shorthand } -> candidates
        else -> marked
    }
    val chosen = pool.maxByOrNull { it.cents } ?: return
    if (pool.size > 1 || chosen.doubtful) warnings += QuickEntryWarning.AmbiguousAmount
    val range = consume(chosen.first, chosen.last)
    amount = QuickEntryField(chosen.cents, QuickEntryOrigin.WRITTEN, listOf(range))
}

private class ThousandExtra(val cents: Long, val last: Int)

private fun QuickEntryScan.thousandExtra(index: Int): ThousandExtra? {
    if (!tokens[index].norm.all(Char::isAsciiDigit) || !isWordAt(index + 2, setOf(JOINING_WORD))) return null
    val tail = tokens.getOrNull(index + 3)?.takeIf { !consumed[index + 3] } ?: return null
    return when {
        tail.kind == TokenKind.WORD && tail.norm in words.half -> ThousandExtra(HALF_THOUSAND_CENTS, index + 3)
        tail.kind == TokenKind.NUMBER && tail.norm.length <= GROUP_SIZE && tail.norm.all(Char::isAsciiDigit) &&
            tail.norm.toLong() > 0 && !followedByDecimal(index + 3) ->
            ThousandExtra(tail.norm.toLong() * CENTS_PER_UNIT, index + 3)
        else -> null
    }
}

private fun QuickEntryScan.followedByDecimal(index: Int): Boolean {
    val next = tokens.getOrNull(index + 1) ?: return false
    return next.kind == TokenKind.NUMBER && !consumed[index + 1]
}

private fun QuickEntryScan.continuesAfterThousand(index: Int): Boolean {
    val next = tokens.getOrNull(index + 2) ?: return false
    if (next.kind == TokenKind.NUMBER && !consumed[index + 2]) return true
    val after = tokens.getOrNull(index + 3)
    return next.kind == TokenKind.WORD && next.norm == JOINING_WORD && after?.kind == TokenKind.NUMBER
}

private fun QuickEntryScan.rejectMagnitude(index: Int) {
    warnings += QuickEntryWarning.UnsupportedAmount
    excluded[index] = true
    var position = index + 1
    while (position < tokens.size && !consumed[position]) {
        val token = tokens[position]
        val joined = token.kind == TokenKind.WORD &&
            (token.norm == JOINING_WORD || token.norm in words.thousand || token.norm in words.unsupportedMagnitude)
        if (token.kind == TokenKind.NUMBER) excluded[position] = true else if (!joined) break
        position++
    }
}
