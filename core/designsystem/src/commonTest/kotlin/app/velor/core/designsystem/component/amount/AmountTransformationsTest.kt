package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PREFIX = "R$\u00A0"
private const val EMPTY = "R$\u00A00,00"

class AmountTransformationsTest {

    private fun typed(
        text: String,
        signed: Boolean = false,
        before: String = "",
        keepZero: Boolean = false,
    ): String {
        val state = TextFieldState(before)
        state.edit {
            append(text)
            with(AmountInputTransformation(signed) { keepZero }) { transformInput() }
        }
        return state.text.toString()
    }

    private fun shown(text: String, prefix: String = PREFIX): String {
        val state = TextFieldState(text)
        state.edit { with(AmountOutputTransformation({ prefix }, { EMPTY })) { transformOutput() } }
        return state.text.toString()
    }

    @Test
    fun `GIVEN separators and symbol WHEN pasted THEN only the digits stay`() {
        assertEquals("123456", typed("R$ 1.234,56"))
        assertEquals("5", typed("005"))
    }

    @Test
    fun `GIVEN only zeros WHEN typed THEN one stays until another digit comes`() {
        assertEquals("0", typed("0"))
        assertEquals("0", typed("0,00"))
        assertEquals("5", typed("5", before = "0"))
        assertEquals("R$\u00A00,00", shown("0"))
    }

    @Test
    fun `GIVEN a field that keeps the zero WHEN the digits are erased THEN a zero stays`() {
        assertEquals("0", typed("", keepZero = true))
        assertEquals("-0", typed("-", signed = true, keepZero = true))
        assertEquals("5", typed("5", before = "0", keepZero = true))
        assertEquals("-5", typed("5", signed = true, before = "-0", keepZero = true))
        assertEquals("", typed(""))
    }

    @Test
    fun `GIVEN a negative zero WHEN it is erased THEN the sign goes away`() {
        val state = TextFieldState("-0")
        state.edit {
            delete(1, 2)
            with(AmountInputTransformation(signed = true) { true }) { transformInput() }
        }
        assertEquals("0", state.text.toString())
    }

    @Test
    fun `GIVEN the largest amount WHEN another digit is typed THEN it is refused`() {
        assertEquals("99999999999", typed("1", before = "99999999999"))
    }

    @Test
    fun `GIVEN a signed field WHEN the minus is typed again THEN the sign flips`() {
        assertEquals("-250", typed("-", signed = true, before = "250"))
        assertEquals("250", typed("-", signed = true, before = "-250"))
        assertEquals("250", typed("-", before = "250"))
    }

    @Test
    fun `GIVEN digits WHEN shown THEN they fill the cents and are grouped`() {
        assertEquals("R$\u00A00,05", shown("5"))
        assertEquals("R$\u00A025,50", shown("2550"))
        assertEquals("R$\u00A0123,45", shown("12345"))
        assertEquals("R$\u00A01.234,56", shown("123456"))
        assertEquals("R$\u00A0999.999.999,99", shown("99999999999"))
        assertEquals("1.234,56", shown("123456", prefix = ""))
    }

    @Test
    fun `GIVEN a negative amount WHEN shown THEN the minus comes before the symbol`() {
        assertEquals("\u2212R$\u00A02,50", shown("-250"))
        assertEquals("\u2212R$\u00A00,00", shown("-0"))
        assertEquals("\u2212R$\u00A01.234,56", shown("-123456"))
    }

    @Test
    fun `GIVEN no digit WHEN shown THEN the empty text appears`() {
        assertEquals(EMPTY, shown(""))
        assertEquals(EMPTY, shown("-"))
    }
}
