package app.velor.core.designsystem.component.bank

import kotlin.test.Test
import kotlin.test.assertEquals

class BankMathTest {

    @Test
    fun `GIVEN a phone width WHEN counting columns THEN three tiles fit`() {
        assertEquals(3, bankColumns(availableWidth = 328f, tileWidth = 96f, gap = 8f))
    }

    @Test
    fun `GIVEN a very narrow width WHEN counting columns THEN it keeps two`() {
        assertEquals(2, bankColumns(availableWidth = 120f, tileWidth = 96f, gap = 8f))
    }

    @Test
    fun `GIVEN a wide area WHEN counting columns THEN it stops at four`() {
        assertEquals(4, bankColumns(availableWidth = 900f, tileWidth = 96f, gap = 8f))
    }
}
