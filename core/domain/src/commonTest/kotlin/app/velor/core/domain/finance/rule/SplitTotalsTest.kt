package app.velor.core.domain.finance.rule

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SplitTotalsTest {

    @Test
    fun `GIVEN totals in several currencies WHEN splitting THEN the principal is apart from the others in order`() {
        val totals = listOf(CurrencyAmount("BRL", -500L), CurrencyAmount("USD", 1_000L), CurrencyAmount("EUR", -200L))

        val split = totals.splitByPrincipal("BRL")

        assertEquals(-500L, split.principalCents)
        assertEquals(listOf(CurrencyAmount("USD", 1_000L), CurrencyAmount("EUR", -200L)), split.others)
    }

    @Test
    fun `GIVEN no total in the principal currency WHEN splitting THEN the principal is null and the rest stays`() {
        val totals = listOf(CurrencyAmount("USD", 1_000L))

        val split = totals.splitByPrincipal("BRL")

        assertNull(split.principalCents)
        assertEquals(totals, split.others)
    }

    @Test
    fun `GIVEN no totals WHEN splitting THEN both are empty`() {
        val split = emptyList<CurrencyAmount>().splitByPrincipal("BRL")

        assertNull(split.principalCents)
        assertEquals(emptyList(), split.others)
    }
}
