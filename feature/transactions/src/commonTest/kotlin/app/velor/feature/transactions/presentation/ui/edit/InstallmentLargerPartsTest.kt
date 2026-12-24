package app.velor.feature.transactions.presentation.ui.edit

import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.rule.splitInstallments
import app.velor.feature.transactions.presentation.ui.edit.viewmodel.InstallmentPlan
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class InstallmentLargerPartsTest {

    private fun largerParts(count: Int, totalCents: Long = 10_000L): Int {
        val parts = (splitInstallments(totalCents, count) as FinanceResult.Success).value
        return InstallmentPlan(parts, totalCents, LocalDate(2026, 12, 23)).largerPartsCount()
    }

    @Test
    fun `GIVEN an exact division WHEN counting the larger parts THEN there is none`() {
        assertEquals(0, largerParts(count = 4))
    }

    @Test
    fun `GIVEN cents left over WHEN counting the larger parts THEN there is one per cent left`() {
        assertEquals(listOf(1, 4, 4, 16), listOf(3, 7, 12, 48).map { largerParts(it) })
        assertEquals(1, largerParts(count = 3, totalCents = -10_000L))
    }
}
