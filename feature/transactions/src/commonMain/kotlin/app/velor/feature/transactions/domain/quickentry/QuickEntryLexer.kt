package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.rule.foldForSearch

internal enum class TokenKind { WORD, NUMBER, CURRENCY, JOINER, PUNCT }

internal class Token(val kind: TokenKind, val start: Int, val end: Int, val norm: String) {
    val isWordOrNumber get() = kind == TokenKind.WORD || kind == TokenKind.NUMBER
}

private const val NUMBER_JOINERS = ".,/:"

internal fun numbersIn(text: String): Set<String> =
    tokenize(text).filter { it.kind == TokenKind.NUMBER }.map { it.norm }.toSet()

internal fun Char.isAsciiDigit() = this in '0'..'9'

private fun Char.isBlankLike() = isWhitespace() || this == '\u00A0' || this == '\u200B'

internal fun tokenize(text: String): List<Token> {
    val folded = text.foldForSearch()
    val tokens = ArrayList<Token>()
    var index = 0
    while (index < folded.length) {
        if (folded[index].isBlankLike()) {
            index++
            continue
        }
        val (kind, end) = classify(folded, index, tokens.lastOrNull())
        tokens += Token(kind, index, end, folded.substring(index, end))
        index = end
    }
    return tokens
}

private fun classify(text: String, index: Int, previous: Token?): Pair<TokenKind, Int> {
    val char = text[index]
    return when {
        char.isAsciiDigit() -> TokenKind.NUMBER to numberEnd(text, index)
        isCurrencyAt(text, index) -> TokenKind.CURRENCY to index + 2
        char.isLetter() -> TokenKind.WORD to wordEnd(text, index, previous)
        isJoinerAt(text, index) -> TokenKind.JOINER to index + 1
        else -> TokenKind.PUNCT to index + 1
    }
}

private fun isCurrencyAt(text: String, index: Int) =
    text[index] == 'r' && index + 1 < text.length && text[index + 1] == '$' &&
        (index == 0 || !text[index - 1].isLetterOrDigit())

private fun isJoinerAt(text: String, index: Int) =
    text[index] == '-' && index > 0 && index + 1 < text.length &&
        text[index - 1].isLetterOrDigit() && text[index + 1].isLetter()

private fun numberEnd(text: String, start: Int): Int {
    var end = start
    while (end < text.length && text[end].isAsciiDigit()) end++
    while (end + 1 < text.length && text[end] in NUMBER_JOINERS && text[end + 1].isAsciiDigit()) {
        end++
        while (end < text.length && text[end].isAsciiDigit()) end++
    }
    return end
}

private fun wordEnd(text: String, start: Int, previous: Token?): Int {
    val gluedToNumber = text[start] == 'x' && previous?.kind == TokenKind.NUMBER && previous.end == start &&
        start + 1 < text.length && text[start + 1].isAsciiDigit()
    if (gluedToNumber || isMultiplierMark(text, start)) return start + 1
    var end = start + 1
    while (end < text.length && (text[end].isLetter() || text[end].isAsciiDigit())) end++
    return end
}

private fun isMultiplierMark(text: String, start: Int): Boolean {
    if (text[start] != 'x' || start + 1 >= text.length || !text[start + 1].isAsciiDigit()) return false
    var end = start + 1
    while (end < text.length && text[end].isLetterOrDigit()) {
        if (!text[end].isAsciiDigit()) return false
        end++
    }
    return true
}
