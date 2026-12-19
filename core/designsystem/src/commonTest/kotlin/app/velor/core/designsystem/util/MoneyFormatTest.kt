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
}
