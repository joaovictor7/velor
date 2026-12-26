package app.velor.core.domain.finance.model

import kotlin.math.abs

private const val MINUS = '-'

/**
 * Money typed in a text field: digits fill the cents from the right. [prefilled] marks a value that was not typed by
 * the person (the current balance, for instance): the first digit replaces it instead of extending it, and screens
 * hide it while the values are hidden. On a [prefilled] value [signChosen] means the text holds the "-" that inverts
 * its sign, and the first digit typed after that "-" keeps the inverted sign.
 */
data class AmountInput(
    val magnitudeCents: Long = 0L,
    val negative: Boolean = false,
    val prefilled: Boolean = false,
    val signChosen: Boolean = false,
) {
    val cents get() = signedAmount(magnitudeCents, negative)

    /**
     * The text the field holds: an optional "-" and the digits. A [prefilled] value has no digits in it, and its "-"
     * is there only while it inverts the sign.
     */
    val typedText: String
        get() {
            if (prefilled) return if (signChosen) MINUS.toString() else ""
            val minus = if (negative) MINUS.toString() else ""
            return minus + if (magnitudeCents == 0L) "" else magnitudeCents.toString()
        }

    override fun toString() = "AmountInput"

    /**
     * This state after the field text changed to [text]; a value above the limit is ignored. On a [prefilled] value a
     * text without digits flips the sign when its "-" comes or goes, and the same text again changes nothing.
     */
    fun typed(text: String): AmountInput {
        val digits = text.filter { it in '0'..'9' }
        val minus = text.startsWith(MINUS)
        if (prefilled && digits.isEmpty()) {
            return if (minus == signChosen) this else copy(negative = !negative, signChosen = minus)
        }
        val typedCents = digits.ifEmpty { "0" }.toLongOrNull()
        if (typedCents == null || typedCents > FinanceLimits.MAX_AMOUNT_CENTS) return this
        val typedNegative = if (prefilled && signChosen && minus) negative else minus
        return AmountInput(magnitudeCents = typedCents, negative = typedNegative)
    }

    companion object {
        fun prefilled(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0, prefilled = true)

        fun of(cents: Long) = AmountInput(magnitudeCents = abs(cents), negative = cents < 0)
    }
}

fun signedAmount(magnitudeCents: Long, negative: Boolean): Long = if (negative) -magnitudeCents else magnitudeCents
