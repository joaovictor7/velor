package app.velor.core.designsystem.util

import app.velor.core.domain.finance.model.AmountInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoneyFormatTest {

    @Test
    fun `GIVEN a large negative value WHEN formatting THEN groups and sign are right`() {
        assertEquals("\u2212R$\u00A01.234.567,89", formatBrl(-123_456_789L))
    }

    @Test
    fun `GIVEN any value WHEN formatting THEN the only space is not breakable`() {
        listOf(0L, 5L, 163_425L, -4_990L, 99_999_999_999L).forEach { cents ->
            val text = formatBrl(cents, showPlus = true)

            assertFalse(text.contains(' '), text)
            assertTrue(text.contains("R$\u00A0"), text)
        }
    }

    @Test
    fun `GIVEN the plus option WHEN formatting THEN only positive values get it`() {
        assertEquals("+R$\u00A01,00", formatBrl(100L, showPlus = true))
        assertEquals("R$\u00A00,00", formatBrl(0L, showPlus = true))
    }

    @Test
    fun `GIVEN a negative zero entry WHEN formatting the input THEN the minus still shows`() {
        assertEquals("\u2212R$\u00A00,00", formatAmountInput(AmountInput(negative = true)))
        assertEquals("R$\u00A00,12", formatAmountInput(AmountInput(magnitudeCents = 12L)))
    }

    @Test
    fun `GIVEN each known currency WHEN formatting THEN the symbol and the layout are right`() {
        mapOf(
            "BRL" to "R$",
            "USD" to "US$",
            "EUR" to "\u20AC",
            "GBP" to "\u00A3",
            "CAD" to "C$",
            "AUD" to "A$",
            "CHF" to "CHF",
            "ARS" to "AR$",
        ).forEach { (code, symbol) ->
            assertEquals("$symbol\u00A01.634,25", formatMoney(163_425L, code), code)
            assertEquals(symbol, currencySymbol(code), code)
        }
    }

    @Test
    fun `GIVEN a lower case known code WHEN formatting THEN it is the same as the upper case one`() {
        assertEquals(formatMoney(163_425L, "USD"), formatMoney(163_425L, "usd"))
    }

    @Test
    fun `GIVEN an unknown code WHEN formatting THEN the code in upper case is the symbol`() {
        assertEquals("JPY", currencySymbol("jpy"))
        assertEquals("XYZ\u00A00,05", formatMoney(5L, "xyz"))
    }

    @Test
    fun `GIVEN a large negative value in another currency WHEN formatting THEN groups and sign are right`() {
        assertEquals("\u2212CHF\u00A01.234.567,89", formatMoney(-123_456_789L, "CHF"))
        assertEquals("\u2212AR$\u00A00,01", formatMoney(-1L, "ARS"))
    }

    @Test
    fun `GIVEN the plus option in another currency WHEN formatting THEN only positive values get it`() {
        assertEquals("+US$\u00A01,00", formatMoney(100L, "USD", showPlus = true))
        assertEquals("\u20AC\u00A00,00", formatMoney(0L, "EUR", showPlus = true))
        assertEquals("\u2212£\u00A03,50", formatMoney(-350L, "GBP", showPlus = true))
    }

    @Test
    fun `GIVEN no currency WHEN formatting THEN reais are used and formatBrl is the same`() {
        listOf(0L, 5L, 163_425L, -4_990L, -123_456_789L).forEach { cents ->
            assertEquals(formatBrl(cents), formatMoney(cents))
            assertEquals(formatBrl(cents, showPlus = true), formatMoney(cents, showPlus = true))
            assertEquals(formatBrl(cents), formatMoney(cents, "BRL"))
        }
        assertEquals("R$\u00A01.634,25", formatBrl(163_425L))
    }

    @Test
    fun `GIVEN a negative zero entry in another currency WHEN formatting the input THEN the minus still shows`() {
        assertEquals("\u2212US$\u00A00,00", formatAmountInput(AmountInput(negative = true), "USD"))
        assertEquals("US$\u00A00,12", formatAmountInput(AmountInput(magnitudeCents = 12L), "USD"))
        val minusOneFifty = AmountInput(magnitudeCents = 150L, negative = true)
        assertEquals("\u2212\u20AC\u00A01,50", formatAmountInput(minusOneFifty, "EUR"))
    }
}
