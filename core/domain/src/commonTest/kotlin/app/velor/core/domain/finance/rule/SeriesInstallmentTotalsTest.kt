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

class SeriesInstallmentTotalsTest : BaseTest() {

    private val accounts = listOf(account("a"))
    private val plan = series(
        kind = SeriesKind.INSTALLMENT,
        amountCents = -10_000L,
        installments = 4,
        startDate = LocalDate(2026, 8, 10),
    )
    private val parcels: List<FinancialTransaction> =
        planNewSeries(plan, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts

    private fun edit(targetId: String, scope: SeriesScope, change: OccurrenceEdit, among: List<FinancialTransaction>) =
        planOccurrenceEdit(plan, among, targetId, scope, change, accounts, TODAY, NOW).getOrNull()!!

    private fun SeriesWrite.resulting(among: List<FinancialTransaction>) =
        among.map { old -> upserts.firstOrNull { it.id == old.id } ?: old }

    @Test
    fun `GIVEN pending installments WHEN changing the amount of only the first THEN the total follows and the start stays`() {
        val write = edit(parcels[0].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -2_000L), parcels)

        assertEquals(-2_000L + parcels.drop(1).sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(plan.startDate, write.series?.startDate)
    }

    @Test
    fun `GIVEN pending installments WHEN changing the amount and the date of only the first THEN both follow`() {
        val moved = LocalDate(2026, 8, 12)

        val write = edit(
            parcels[0].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -2_000L, date = moved), parcels,
        )

        assertEquals(-2_000L + parcels.drop(1).sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(moved, write.series?.startDate)
    }

    @Test
    fun `GIVEN pending installments WHEN moving the date of only the second THEN the series stays as it is`() {
        val write = edit(parcels[1].id, SeriesScope.THIS_ONLY, OccurrenceEdit(date = LocalDate(2026, 9, 12)), parcels)

        assertNull(write.series)
    }

    @Test
    fun `GIVEN pending installments WHEN changing the day from the first THEN the start date follows the first`() {
        val write = edit(parcels[0].id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 20), parcels)

        assertEquals(LocalDate(2026, 8, 20), write.series?.startDate)
        assertEquals(20, write.series?.dayOfMonth)
        assertEquals(parcels.sumOf { it.amountCents }, write.series?.amountCents)
    }

    @Test
    fun `GIVEN pending installments WHEN changing the amount from the second THEN the total is the sum of the results`() {
        val write = edit(parcels[1].id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = -3_000L), parcels)

        assertEquals(write.resulting(parcels).sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(plan.startDate, write.series?.startDate)
    }

    @Test
    fun `GIVEN an installment deleted WHEN changing the amount of another THEN the total is what is left`() {
        val deleted = planOccurrenceDeletion(
            plan, parcels, parcels[2].id, SeriesScope.THIS_ONLY, accounts, TODAY, NOW,
        ).getOrNull()!!
        val left = parcels.filterNot { it.id in deleted.deletedTransactionIds }

        val write = edit(left[1].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -3_000L), left)

        assertEquals(left.sumOf { it.amountCents }, deleted.series?.amountCents)
        assertEquals(3, left.size)
        assertEquals(left[0].amountCents - 3_000L + left[2].amountCents, write.series?.amountCents)
        assertNotNull(write.series)
    }

    @Test
    fun `GIVEN the first installment deleted WHEN changing the amount of another THEN the start date is kept`() {
        val deleted = planOccurrenceDeletion(
            plan, parcels, parcels[0].id, SeriesScope.THIS_ONLY, accounts, TODAY, NOW,
        ).getOrNull()!!
        val left = parcels.filterNot { it.id in deleted.deletedTransactionIds }

        val write = edit(left[0].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -3_000L), left)

        assertEquals(plan.startDate, write.series?.startDate)
    }
}
