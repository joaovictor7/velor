package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.placeCursorAtEnd

internal const val TYPED_MINUS = '-'
internal const val SHOWN_MINUS = '\u2212'
internal const val ZERO_DIGIT = "0"
private const val MAX_DIGITS = 11
private const val MIN_DIGITS = 3
private const val FRACTION_DIGITS = 2
private const val GROUP_SIZE = 3

/**
 * Keeps the digits of what is typed or pasted, without leading zeros; separators and the currency symbol are dropped.
 * What is inserted goes to the end and a collapsed cursor stays there; what replaces a selection stays in its place.
 * A lone "0" stays, so typing it over a prefilled amount makes it zero; with [keepZero] it also comes back when the
 * last digit is erased, and erasing it drops the sign.
 * With [signed] a minus anywhere flips the sign, kept as a leading "-". A digit past the largest amount is refused.
 */
internal class AmountInputTransformation(
    private val signed: Boolean,
    private val keepZero: () -> Boolean,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = textWithInsertionAtEnd()
        val typedDigits = typed.filter { it in '0'..'9' }.let { it.trimStart('0').ifEmpty { it.take(1) } }
        val restoreZero = typedDigits.isEmpty() && keepZero()
        val digits = if (restoreZero) ZERO_DIGIT else typedDigits
        if (digits.length > MAX_DIGITS) {
            revertAllChanges()
            return
        }
        val zeroErased = restoreZero && originalText.toString() == "$TYPED_MINUS$ZERO_DIGIT"
        val negative = signed && !zeroErased && typed.count { it == TYPED_MINUS || it == SHOWN_MINUS } % 2 == 1
        val amount = if (negative) "$TYPED_MINUS$digits" else digits
        if (amount != toString()) replace(0, length, amount)
        if (selection.collapsed) placeCursorAtEnd()
    }

    // Compares texts: the web replaces the whole value on every key, so `changes` does not show what was inserted.
    private fun TextFieldBuffer.textWithInsertionAtEnd(): String {
        val text = toString()
        val added = text.length - originalText.length
        if (!originalSelection.collapsed || added <= 0) return text
        val start = text.commonPrefixWith(originalText).length
        if (text.substring(start + added) != originalText.substring(start)) return text
        return originalText.toString() + text.substring(start, start + added)
    }
}

/**
 * Draws the digits as money: "2550" with the [prefix] "R$ " is "R$ 25,50". Only inserts around the digits, so the
 * cursor and the selection keep their place among them. While there is no digit it draws [emptyText]. Both are
 * read when drawing, so one instance serves the whole life of the field; a new one would restart the keyboard session.
 */
internal class AmountOutputTransformation(
    private val prefix: () -> String,
    private val emptyText: () -> String,
) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val negative = length > 0 && charAt(0) == TYPED_MINUS
        val start = if (negative) 1 else 0
        if (length == start) {
            replace(0, length, emptyText())
            return
        }
        insert(start, "0".repeat((MIN_DIGITS - (length - start)).coerceAtLeast(0)))
        insert(length - FRACTION_DIGITS, ",")
        var separator = length - FRACTION_DIGITS - 1 - GROUP_SIZE
        while (separator > start) {
            insert(separator, ".")
            separator -= GROUP_SIZE
        }
        insert(start, prefix())
        if (negative) replace(0, 1, SHOWN_MINUS.toString())
    }
}
