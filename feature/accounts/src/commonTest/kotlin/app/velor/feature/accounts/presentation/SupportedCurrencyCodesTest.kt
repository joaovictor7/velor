package app.velor.feature.accounts.presentation

import app.velor.core.designsystem.util.SUPPORTED_CURRENCY_CODES
import app.velor.core.domain.finance.model.SupportedCurrencies
import kotlin.test.Test
import kotlin.test.assertEquals

class SupportedCurrencyCodesTest {

    @Test
    fun `GIVEN the design system list WHEN comparing with the domain THEN both hold the same codes`() {
        assertEquals(SupportedCurrencies.codes, SUPPORTED_CURRENCY_CODES)
    }
}
