package app.velor.core.domain.finance.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AmountInputTest {

    @Test
    fun `GIVEN digits WHEN typed THEN they are the cents and the field keeps the same text`() {
        val typed = AmountInput().typed("12345")

        assertEquals(12_345L, typed.cents)
        assertEquals("12345", typed.typedText)
    }

    @Test
    fun `GIVEN a prefilled value WHEN typing the first digit THEN it replaces the value and drops the sign`() {
        val prefilled = AmountInput.prefilled(-5_000L)
        val typed = prefilled.typed("7")

        assertEquals("", prefilled.typedText)
        assertEquals(7L, typed.cents)
        assertFalse(typed.prefilled)
    }

    @Test
    fun `GIVEN a prefilled value WHEN typing zero THEN it becomes a typed zero`() {
        assertEquals(AmountInput(), AmountInput.prefilled(5_000L).typed("0"))
    }

    @Test
    fun `GIVEN a typed value WHEN the text is erased THEN it goes back to zero`() {
        assertEquals(AmountInput(), AmountInput(magnitudeCents = 123L, negative = true).typed(""))
    }

    @Test
    fun `GIVEN a minus WHEN typed THEN the value is negative, also before the first digit`() {
        assertEquals(-250L, AmountInput().typed("-250").cents)
        assertEquals(AmountInput(negative = true), AmountInput().typed("-"))
        assertEquals("-", AmountInput(negative = true).typedText)
        assertEquals("-250", AmountInput.of(-250L).typedText)
    }

    @Test
    fun `GIVEN the limit WHEN a larger amount is typed THEN it is ignored`() {
        val full = AmountInput(magnitudeCents = FinanceLimits.MAX_AMOUNT_CENTS)

        assertEquals(full, full.typed("${FinanceLimits.MAX_AMOUNT_CENTS}1"))
        assertEquals(full, full.typed("9".repeat(30)))
    }

    @Test
    fun `GIVEN a prefilled balance WHEN typing only the minus THEN the sign flips, stays prefilled and flips back`() {
        listOf(5_000L, -5_000L).forEach { cents ->
            val flipped = AmountInput.prefilled(cents).typed("-")
            val restored = flipped.typed("")

            assertTrue(flipped.prefilled)
            assertEquals(-cents, flipped.cents)
            assertTrue(restored.prefilled)
            assertEquals(cents, restored.cents)
        }
    }

    @Test
    fun `GIVEN a prefilled balance WHEN choosing the sign and typing THEN the chosen sign stays`() {
        val negative = AmountInput.prefilled(10_000L).typed("-")
        val positive = AmountInput.prefilled(-10_000L).typed("-")
        val restored = AmountInput.prefilled(10_000L).typed("-").typed("")

        assertEquals("-", negative.typedText)
        assertEquals(-50L, negative.typed("-5").typed("-50").cents)
        assertEquals("-", positive.typedText)
        assertEquals(5L, positive.typed("-5").cents)
        assertEquals(1L, restored.typed("1").cents)
    }

    @Test
    fun `GIVEN a positive prefilled balance WHEN the minus is typed twice THEN it is the original again`() {
        assertEquals(AmountInput.prefilled(500L), AmountInput.prefilled(500L).typed("-").typed(""))
    }

    @Test
    fun `GIVEN an inverted prefilled balance WHEN a digit follows the minus THEN the inverted sign stays`() {
        assertEquals(-5L, AmountInput.prefilled(500L).typed("-").typed("-5").cents)
        assertEquals(5L, AmountInput.prefilled(-500L).typed("-").typed("-5").cents)
    }

    @Test
    fun `GIVEN an inverted negative balance WHEN typing zero and a digit THEN the value is positive`() {
        val zero = AmountInput.prefilled(-500L).typed("-").typed("-0")

        assertEquals("", zero.typedText)
        assertEquals(5L, zero.typed("5").cents)
    }

    @Test
    fun `GIVEN an inverted negative balance WHEN erasing twice THEN the original comes back`() {
        val erased = AmountInput.prefilled(-500L).typed("-").typed("")

        assertEquals(AmountInput.prefilled(-500L), erased)
        assertEquals(AmountInput.prefilled(-500L), erased.typed(""))
    }

    @Test
    fun `GIVEN a prefilled balance WHEN the same text comes again THEN nothing changes`() {
        listOf(500L, -500L).forEach { cents ->
            val prefilled = AmountInput.prefilled(cents)
            val inverted = prefilled.typed("-")

            assertEquals(prefilled, prefilled.typed(""))
            assertEquals(inverted, inverted.typed("-"))
        }
    }

    @Test
    fun `GIVEN a zero typed over a prefilled balance WHEN typing the minus and a digit THEN it is negative`() {
        val negative = AmountInput.prefilled(500L).typed("0").typed("-0")

        assertEquals("-", negative.typedText)
        assertEquals(-5L, negative.typed("-5").cents)
    }

    @Test
    fun `GIVEN a negative prefilled balance WHEN inverted twice and typing THEN the value is positive`() {
        assertEquals(5L, AmountInput.prefilled(-500L).typed("-").typed("").typed("5").cents)
    }

    @Test
    fun `GIVEN a typed amount WHEN printed THEN the value never shows`() {
        assertEquals("AmountInput", AmountInput(magnitudeCents = 123_456L).toString())
    }
}
