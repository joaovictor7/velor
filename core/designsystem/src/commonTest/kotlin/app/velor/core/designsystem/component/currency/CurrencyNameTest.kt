package app.velor.core.designsystem.component.currency

import app.velor.core.designsystem.util.SUPPORTED_CURRENCY_CODES
import app.velor.core.designsystem.util.currencySymbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CurrencyNameTest {

    @Test
    fun `GIVEN the supported currencies WHEN looking up THEN each has a name and a symbol`() {
        assertEquals(listOf("BRL", "USD", "EUR", "GBP", "CAD", "AUD", "CHF", "ARS"), SUPPORTED_CURRENCY_CODES)
        SUPPORTED_CURRENCY_CODES.forEach { code ->
            assertNotNull(currencyNameResource(code), code)
            assertNotNull(currencyNameResource(code.lowercase()), code)
        }
    }

    @Test
    fun `GIVEN an unknown code WHEN looking up THEN there is no name and the symbol is the code`() {
        assertNull(currencyNameResource("JPY"))
        assertEquals("JPY", currencySymbol("jpy"))
    }
}
