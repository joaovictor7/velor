package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.series
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SeriesTotalsAfterChangeTest : BaseTest() {

    private val accounts = listOf(account("a"))
    private val plan = series(
        kind = SeriesKind.INSTALLMENT,
        amountCents = -10_000L,
        installments = 4,
        startDate = LocalDate(2026, 8, 10),
    )
    private val parcels: List<FinancialTransaction> =
        planNewSeries(plan, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts

    private fun delete(targetId: String, scope: SeriesScope) =
        planOccurrenceDeletion(plan, parcels, targetId, scope, accounts, TODAY, NOW).getOrNull()!!

    @Test
    fun `GIVEN pending installments WHEN deleting only one THEN the total is what is left and the undo brings it back`() {
        val write = delete(parcels[1].id, SeriesScope.THIS_ONLY)

        assertEquals(parcels.filter { it.id != parcels[1].id }.sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(4, write.series?.installments)
        assertEquals(plan.amountCents, write.inverse(plan, parcels, NOW).series?.amountCents)
    }

    @Test
    fun `GIVEN pending installments WHEN deleting this and the next THEN the total is the sum of the earlier ones`() {
        val write = delete(parcels[2].id, SeriesScope.THIS_AND_NEXT)

        assertEquals(parcels.take(2).sumOf { it.amountCents }, write.series?.amountCents)
    }

    @Test
    fun `GIVEN pending installments WHEN deleting the first THEN the start date stays and the total follows`() {
        val write = delete(parcels[0].id, SeriesScope.THIS_ONLY)

        assertEquals(parcels.drop(1).sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(plan.startDate, write.series?.startDate)
    }

    @Test
    fun `GIVEN pending installments WHEN editing from the second without changing the amount THEN the series is not rewritten`() {
        val same = OccurrenceEdit(amountCents = parcels[1].amountCents)

        val write = planOccurrenceEdit(plan, parcels, parcels[1].id, SeriesScope.THIS_AND_NEXT, same, accounts, TODAY, NOW)
            .getOrNull()

        assertNotNull(write)
        assertNull(write.series)
    }
}
