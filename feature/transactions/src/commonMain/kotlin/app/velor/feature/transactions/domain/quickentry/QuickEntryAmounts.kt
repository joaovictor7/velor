package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.FinanceLimits

internal const val NOT_AMOUNT = -1L
internal const val AMOUNT_TOO_LARGE = -2L

private const val CENTS_PER_UNIT = 100L
private const val GROUP_SIZE = 3
private const val MAX_FIRST_GROUP = 3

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

private class AmountCandidate(val first: Int, val last: Int, val cents: Long, val marked: Boolean)

internal fun QuickEntryScan.recognizeInstallments() {
    var index = 0
    while (index < tokens.size - 1) {
        val number = tokens[index]
        val marker = tokens[index + 1]
        val isInstallmentMark = number.kind == TokenKind.NUMBER && !consumed[index] &&
            marker.kind == TokenKind.WORD && !consumed[index + 1] && marker.norm in words.installmentMarkers &&
            number.norm.all(Char::isAsciiDigit)
        if (isInstallmentMark) readInstallmentMark(index)
        index++
    }
}

private fun QuickEntryScan.readInstallmentMark(index: Int) {
    val count = tokens[index].norm.toIntOrNull()
    if (count == null || count !in FinanceLimits.INSTALLMENTS_MIN..FinanceLimits.INSTALLMENTS_MAX) {
        excluded[index] = true
        warnings += QuickEntryWarning.InvalidInstallments
        return
    }
    if (!installmentsEnabled || installments != null) {
        excluded[index] = true
        return
    }
    val perInstallment = readPerInstallmentValue(index + 2)
    if (perInstallment == null) {
        val range = consume(index, index + 1)
        installments = QuickEntryField(
            QuickEntryInstallments(count, QuickInstallmentMode.TOTAL),
            QuickEntryOrigin.WRITTEN,
            listOf(range),
        )
        return
    }
    if (perInstallment.cents * count > FinanceLimits.MAX_AMOUNT_CENTS) {
        excluded[index] = true
        excluded[perInstallment.valueIndex] = true
        warnings += QuickEntryWarning.AmountTooLarge
        return
    }
    val range = consume(index, index + 2)
    installments = QuickEntryField(
        QuickEntryInstallments(count, QuickInstallmentMode.PER_INSTALLMENT),
        QuickEntryOrigin.WRITTEN,
        listOf(range),
    )
    val valueRange = consume(perInstallment.first, perInstallment.last)
    amount = QuickEntryField(perInstallment.cents, QuickEntryOrigin.WRITTEN, listOf(valueRange))
}

private class PerInstallmentValue(val first: Int, val last: Int, val valueIndex: Int, val cents: Long)

private fun QuickEntryScan.readPerInstallmentValue(linkIndex: Int): PerInstallmentValue? {
    val link = tokens.getOrNull(linkIndex) ?: return null
    if (link.kind != TokenKind.WORD || consumed[linkIndex] || link.norm !in words.installmentValueLinks) return null
    var valueIndex = linkIndex + 1
    if (isCurrencyPrefix(valueIndex)) valueIndex++
    val number = tokens.getOrNull(valueIndex) ?: return null
    if (number.kind != TokenKind.NUMBER || consumed[valueIndex]) return null
    val cents = parseAmountCents(number.norm)
    if (cents <= 0) return null
    val suffix = tokens.getOrNull(valueIndex + 1)
    val last = if (suffix != null && suffix.kind == TokenKind.WORD && suffix.norm in words.amountSuffixes) {
        valueIndex + 1
    } else {
        valueIndex
    }
    return PerInstallmentValue(first = linkIndex + 1, last = last, valueIndex = valueIndex, cents = cents)
}

private fun QuickEntryScan.isCurrencyPrefix(index: Int): Boolean {
    val token = tokens.getOrNull(index) ?: return false
    return !consumed[index] && (token.kind == TokenKind.CURRENCY ||
        (token.kind == TokenKind.WORD && token.norm in words.currencyPrefixes))
}

internal fun QuickEntryScan.recognizeAmount() {
    if (amount != null) return
    val covered = accountCoverage()
    val candidates = ArrayList<AmountCandidate>()
    for (index in tokens.indices) {
        val token = tokens[index]
        if (token.kind != TokenKind.NUMBER || consumed[index] || excluded[index] || covered[index]) continue
        val next = tokens.getOrNull(index + 1)?.takeIf { it.kind == TokenKind.WORD && !consumed[index + 1] }
        val centsSuffix = next != null && next.norm in words.centsSuffixes
        val amountSuffix = next != null && next.norm in words.amountSuffixes
        val glued = next != null && next.start == token.end && !centsSuffix && !amountSuffix
        if (glued) continue
        val cents = if (centsSuffix) parseWholeCents(token.norm) else parseAmountCents(token.norm)
        if (cents == AMOUNT_TOO_LARGE) warnings += QuickEntryWarning.AmountTooLarge
        if (cents <= 0) continue
        val prefixed = isCurrencyPrefix(index - 1)
        candidates += AmountCandidate(
            first = if (prefixed) index - 1 else index,
            last = if (centsSuffix || amountSuffix) index + 1 else index,
            cents = cents,
            marked = prefixed || centsSuffix || amountSuffix,
        )
    }
    val pool = candidates.filter { it.marked }.ifEmpty { candidates }
    val chosen = pool.maxByOrNull { it.cents } ?: return
    if (pool.size > 1) warnings += QuickEntryWarning.AmbiguousAmount
    val range = consume(chosen.first, chosen.last)
    amount = QuickEntryField(chosen.cents, QuickEntryOrigin.WRITTEN, listOf(range))
}
