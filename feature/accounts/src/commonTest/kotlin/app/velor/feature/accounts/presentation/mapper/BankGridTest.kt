package app.velor.feature.accounts.presentation.mapper

import app.velor.core.domain.finance.model.Institution
import app.velor.feature.accounts.presentation.BRADESCO
import app.velor.feature.accounts.presentation.CAIXA
import app.velor.feature.accounts.presentation.INTER
import app.velor.feature.accounts.presentation.ITAU
import app.velor.feature.accounts.presentation.NUBANK
import app.velor.feature.accounts.presentation.SANTANDER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BankGridTest {

    @Test
    fun `GIVEN every featured bank WHEN building the grid THEN it follows the design order`() {
        val catalog = listOf(CAIXA, BRADESCO, SANTANDER, ITAU, INTER, NUBANK)

        assertEquals(listOf(NUBANK, INTER, ITAU, BRADESCO, CAIXA), catalog.bankGrid(selectedIspb = null))
    }

    @Test
    fun `GIVEN a featured bank missing from the catalog WHEN building the grid THEN it is skipped`() {
        assertEquals(listOf(NUBANK, ITAU), listOf(ITAU, SANTANDER, NUBANK).bankGrid(selectedIspb = null))
    }

    @Test
    fun `GIVEN a selected bank outside the featured ones WHEN building the grid THEN it comes last`() {
        val grid = listOf(NUBANK, SANTANDER).bankGrid(selectedIspb = SANTANDER.ispb)

        assertEquals(listOf(NUBANK, SANTANDER), grid)
    }

    @Test
    fun `GIVEN a selected featured bank WHEN building the grid THEN it is not repeated`() {
        assertEquals(listOf(NUBANK, ITAU), listOf(NUBANK, ITAU).bankGrid(selectedIspb = ITAU.ispb))
    }

    @Test
    fun `GIVEN a selected bank that left the catalog WHEN building the grid THEN only the featured ones remain`() {
        assertEquals(listOf(NUBANK), listOf(NUBANK).bankGrid(selectedIspb = "99999999"))
    }

    @Test
    fun `GIVEN an empty catalog WHEN building the grid THEN it is empty`() {
        assertTrue(emptyList<Institution>().bankGrid(selectedIspb = null).isEmpty())
    }
}
