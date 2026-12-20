package app.velor.core.domain.finance.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AmountInputTest {

    private fun AmountInput.type(vararg keys: String) = keys.fold(this) { input, key ->
        input.press(AmountKey.Digits(key))
    }

    @Test
    fun `GIVEN digits WHEN typed THEN they fill the cents from the right`() {
        assertEquals(12_345L, AmountInput().type("1", "2", "3", "4", "5").cents)
    }

    @Test
    fun `GIVEN the double zero key WHEN typed THEN both zeros are appended`() {
        assertEquals(1_200L, AmountInput().type("1", "2", "00").cents)
    }

    @Test
    fun `GIVEN a prefilled value WHEN typing the first digit THEN it replaces the value and drops the sign`() {
        val typed = AmountInput.prefilled(-5_000L).type("7")

        assertEquals(7L, typed.cents)
        assertFalse(typed.prefilled)
        assertFalse(typed.negative)
    }

    @Test
    fun `GIVEN a prefilled value WHEN pressing sign or backspace THEN the sign flips and backspace clears`() {
        val flipped = AmountInput.prefilled(5_000L).press(AmountKey.ToggleSign)
        assertTrue(flipped.prefilled)
        assertEquals(-5_000L, flipped.cents)

        assertEquals(AmountInput(), AmountInput.prefilled(5_000L).press(AmountKey.Backspace))
    }

    @Test
    fun `GIVEN a typed value WHEN pressing backspace or clear THEN the last digit goes or everything goes`() {
        val typed = AmountInput().type("1", "2", "3")

        assertEquals(12L, typed.press(AmountKey.Backspace).cents)
        assertEquals(0L, typed.press(AmountKey.Clear).cents)
    }

    @Test
    fun `GIVEN the limit WHEN another digit would overflow THEN it is ignored`() {
        val full = AmountInput(magnitudeCents = FinanceLimits.MAX_AMOUNT_CENTS)

        assertEquals(full, full.type("1"))
        assertEquals(full, full.type("00"))
    }

    @Test
    fun `GIVEN a signless entry WHEN pressing the sign key THEN nothing changes`() {
        val input = AmountInput(magnitudeCents = 100L)

        assertEquals(input, input.press(AmountKey.ToggleSign, signAllowed = false))
        assertTrue(input.press(AmountKey.ToggleSign).negative)
    }

    @Test
    fun `GIVEN a prefilled balance WHEN choosing the sign and typing THEN the chosen sign stays`() {
        val negative = AmountInput.prefilled(10_000L).press(AmountKey.ToggleSign).type("5", "0", "0", "0")
        val positive = AmountInput.prefilled(-10_000L).press(AmountKey.ToggleSign).type("5", "0", "0", "0")
        val restored = AmountInput.prefilled(10_000L).press(AmountKey.ToggleSign).press(AmountKey.ToggleSign)

        assertEquals(-5_000L, negative.cents)
        assertEquals(5_000L, positive.cents)
        assertEquals(1L, restored.type("1").cents)
    }

    @Test
    fun `GIVEN a prefilled balance WHEN the sign is never chosen THEN the first digit starts a positive value`() {
        assertEquals(5L, AmountInput.prefilled(-10_000L).type("5").cents)
    }

    @Test
    fun `GIVEN a typed amount WHEN printed THEN the value never shows`() {
        assertEquals("AmountInput", AmountInput(magnitudeCents = 123_456L).toString())
        assertEquals("Digits", AmountKey.Digits("7").toString())
    }
}
