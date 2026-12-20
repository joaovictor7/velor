package app.velor.core.designsystem.component.ledger

import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.util.formatBrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DayTotalsTextTest {

    @Test
    fun `GIVEN only the main total WHEN joining THEN it reads as it did before`() {
        assertEquals(formatBrl(-39_792L, showPlus = true), dayTotalsText(-39_792L, "BRL", emptyList()))
        assertEquals("+R$\u00A04.500,00", dayTotalsText(450_000L, "BRL", emptyList()))
    }

    @Test
    fun `GIVEN the main total and others WHEN joining THEN they are separated by a dot and signed`() {
        val others = listOf(CurrencyAmount(12_050L, "USD"), CurrencyAmount(-9_900L, "EUR"))

        assertEquals(
            "\u2212R$\u00A045,00 \u00B7 +US$\u00A0120,50 \u00B7 \u2212\u20AC\u00A099,00",
            dayTotalsText(-4_500L, "BRL", others),
        )
    }

    @Test
    fun `GIVEN a day with only other currencies WHEN joining THEN only they appear`() {
        assertEquals(
            "+CHF\u00A0120,50",
            dayTotalsText(null, "BRL", listOf(CurrencyAmount(12_050L, "CHF"))),
        )
    }

    @Test
    fun `GIVEN nothing WHEN joining THEN there is no text`() {
        assertNull(dayTotalsText(null, "BRL", emptyList()))
    }
}
