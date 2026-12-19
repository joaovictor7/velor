package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeriesEditingTest : BaseTest() {

    private val accounts = listOf(account("a"), account("b"))
    private val edit = OccurrenceEdit(
        description = "New",
        categoryId = "other",
        accountId = "b",
        excludedFromTotals = true,
    )

    // Monthly from April, with April and May paid.
    private val monthly = series(startDate = LocalDate(2026, 4, 10), description = "Old")
    private val monthlyTransactions: List<FinancialTransaction> =
        planNewSeries(monthly, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts.map {
            if (it.occurrenceMonth!! <= YearMonth(2026, 5)) it.copy(settledOn = it.date) else it
        }

    // Four installments from April, with April paid.
    private val installments = series(
        kind = SeriesKind.INSTALLMENT,
        amountCents = -10_000L,
        installments = 4,
        startDate = LocalDate(2026, 4, 10),
    )
    private val installmentTransactions: List<FinancialTransaction> =
        planNewSeries(installments, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts.mapIndexed { index, it ->
            if (index == 0) it.copy(settledOn = it.date) else it
        }

    private fun editMonthly(targetId: String, scope: SeriesScope, change: OccurrenceEdit = edit) =
        planOccurrenceEdit(monthly, monthlyTransactions, targetId, scope, change, accounts, TODAY, NOW)

    private fun deleteMonthly(targetId: String, scope: SeriesScope) =
        planOccurrenceDeletion(monthly, monthlyTransactions, targetId, scope, accounts, TODAY, NOW)

    @Test
    fun `GIVEN the only occurrence of an open monthly series WHEN deleting only it THEN the series is kept`() {
        val only = transaction(
            "s@2026-06", seriesId = "s", occurrenceMonth = YearMonth(2026, 6), date = LocalDate(2026, 6, 10),
        )

        val write = planOccurrenceDeletion(monthly, listOf(only), only.id, SeriesScope.THIS_ONLY, accounts, TODAY, NOW)
            .getOrNull()

        assertNotNull(write)
        assertEquals(false, write.deleteSeries)
        assertEquals(setOf(only.id), write.deletedTransactionIds)
    }

    @Test
    fun `GIVEN the last occurrence of an ended monthly series WHEN deleting only it THEN the series is deleted too`() {
        val ended = monthly.copy(endDate = LocalDate(2026, 6, 30))
        val only = transaction(
            "s@2026-06", seriesId = "s", occurrenceMonth = YearMonth(2026, 6), date = LocalDate(2026, 6, 10),
        )

        val write = planOccurrenceDeletion(ended, listOf(only), only.id, SeriesScope.THIS_ONLY, accounts, TODAY, NOW)
            .getOrNull()

        assertEquals(true, write?.deleteSeries)
    }

    @Test
    fun `GIVEN a pending occurrence WHEN editing only this one THEN changes just it and leaves the series alone`() {
        val write = editMonthly("s@2026-06", SeriesScope.THIS_ONLY).getOrNull()

        assertNotNull(write)
        assertNull(write.series)
        assertEquals(listOf("s@2026-06"), write.upserts.map { it.id })
        assertEquals("New", write.upserts.single().description)
        assertEquals("b", write.upserts.single().accountId)
        assertTrue(write.upserts.single().excludedFromTotals)
    }

    @Test
    fun `GIVEN a paid occurrence WHEN editing only this one THEN fails because paid ones never change`() {
        assertEquals(FinanceError.OccurrenceSettled, editMonthly("s@2026-05", SeriesScope.THIS_ONLY).errorOrNull())
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN editing this and the next THEN skips the paid ones and updates the series`() {
        val write = editMonthly("s@2026-05", SeriesScope.THIS_AND_NEXT, edit.copy(amountCents = -20_000L)).getOrNull()

        assertNotNull(write)
        assertTrue(write.upserts.none { it.occurrenceMonth!! <= YearMonth(2026, 5) })
        assertEquals("s@2026-06", write.upserts.first().id)
        assertEquals(12, write.upserts.size)
        assertTrue(write.upserts.all { it.amountCents == -20_000L && it.description == "New" })
        assertEquals(-20_000L, write.series?.amountCents)
        assertEquals("New", write.series?.description)
    }

    @Test
    fun `GIVEN an occurrence from another series WHEN editing or deleting THEN fails as not in the series`() {
        assertEquals(FinanceError.OccurrenceNotInSeries, editMonthly("missing", SeriesScope.THIS_ONLY).errorOrNull())
        assertEquals(FinanceError.OccurrenceNotInSeries, deleteMonthly("missing", SeriesScope.THIS_ONLY).errorOrNull())
    }

    @Test
    fun `GIVEN an installment series WHEN changing the amount THEN fails as not editable`() {
        val result = planOccurrenceEdit(
            installments,
            installmentTransactions,
            installmentTransactions[1].id,
            SeriesScope.THIS_ONLY,
            edit.copy(amountCents = -1L),
            accounts,
            TODAY,
            NOW,
        )

        assertEquals(FinanceError.AmountNotEditable, result.errorOrNull())
    }

    @Test
    fun `GIVEN installments with the first paid WHEN editing this and the next from the second THEN the paid one is untouched`() {
        val write = planOccurrenceEdit(
            installments,
            installmentTransactions,
            installmentTransactions[1].id,
            SeriesScope.THIS_AND_NEXT,
            edit,
            accounts,
            TODAY,
            NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(installmentTransactions.drop(1).map { it.id }, write.upserts.map { it.id })
        assertTrue(write.upserts.all { it.amountCents == installmentTransactions[it.installmentNumber!! - 1].amountCents })
    }

    @Test
    fun `GIVEN an installment on the statement WHEN editing only it THEN fails because it counts as settled`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1)), account("b"))
        val juneInstallments = planNewSeries(
            installments.copy(startDate = LocalDate(2026, 6, 10)),
            TODAY,
            FakeIdGenerator(),
            NOW,
        ).getOrNull()!!.upserts

        val result = planOccurrenceEdit(
            installments, juneInstallments, juneInstallments.first().id, SeriesScope.THIS_ONLY, edit, onStatement,
            TODAY, NOW,
        )

        assertEquals(FinanceError.OccurrenceSettled, result.errorOrNull())
    }

    @Test
    fun `GIVEN a pending occurrence WHEN deleting only this one THEN deletes just it and keeps the series`() {
        val write = deleteMonthly("s@2026-06", SeriesScope.THIS_ONLY).getOrNull()

        assertNotNull(write)
        assertEquals(setOf("s@2026-06"), write.deletedTransactionIds)
        assertNull(write.series)
        assertTrue(!write.deleteSeries)
    }

    @Test
    fun `GIVEN a deleted occurrence WHEN generating the series again THEN the same id comes back for insertMissing to ignore`() {
        val deleted = deleteMonthly("s@2026-06", SeriesScope.THIS_ONLY).getOrNull()!!.deletedTransactionIds
        val regenerated = monthly.occurrencesFrom(TODAY, FakeIdGenerator(), NOW).map { it.id }

        assertTrue(deleted.all { it in regenerated })
    }

    @Test
    fun `GIVEN a paid occurrence WHEN deleting only this one THEN fails`() {
        assertEquals(FinanceError.OccurrenceSettled, deleteMonthly("s@2026-04", SeriesScope.THIS_ONLY).errorOrNull())
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN deleting this and the next THEN removes only pending ones and ends the series before the target`() {
        val write = deleteMonthly("s@2026-06", SeriesScope.THIS_AND_NEXT).getOrNull()

        assertNotNull(write)
        assertEquals(12, write.deletedTransactionIds.size)
        assertTrue("s@2026-05" !in write.deletedTransactionIds && "s@2026-06" in write.deletedTransactionIds)
        assertEquals(LocalDate(2026, 5, 31), write.series?.endDate)
        assertTrue(!write.deleteSeries)
    }

    @Test
    fun `GIVEN a paid target WHEN deleting this and the next THEN keeps the paid ones and the series never ends before its start`() {
        val write = deleteMonthly("s@2026-04", SeriesScope.THIS_AND_NEXT).getOrNull()

        assertNotNull(write)
        assertTrue(write.deletedTransactionIds.none { it == "s@2026-04" || it == "s@2026-05" })
        assertEquals(monthly.startDate, write.series?.endDate)
    }

    @Test
    fun `GIVEN a series with nothing paid WHEN deleting this and the next from the first THEN deletes the whole series`() {
        val pending = monthlyTransactions.map { it.copy(settledOn = null) }

        val write = planOccurrenceDeletion(
            monthly, pending, "s@2026-04", SeriesScope.THIS_AND_NEXT, accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertTrue(write.deleteSeries)
        assertEquals(pending.map { it.id }.toSet(), write.deletedTransactionIds)
    }

    @Test
    fun `GIVEN installments WHEN deleting one THEN the series keeps its count and total`() {
        val write = planOccurrenceDeletion(
            installments,
            installmentTransactions,
            installmentTransactions[2].id,
            SeriesScope.THIS_ONLY,
            accounts,
            TODAY,
            NOW,
        ).getOrNull()

        assertNotNull(write)
        assertNull(write.series)
        assertEquals(setOf(installmentTransactions[2].id), write.deletedTransactionIds)
    }

    @Test
    fun `GIVEN installments WHEN deleting this and the next THEN does not shorten the series`() {
        val write = planOccurrenceDeletion(
            installments,
            installmentTransactions,
            installmentTransactions[2].id,
            SeriesScope.THIS_AND_NEXT,
            accounts,
            TODAY,
            NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(installmentTransactions.drop(2).map { it.id }.toSet(), write.deletedTransactionIds)
        assertNull(write.series)
    }

    @Test
    fun `GIVEN a new day WHEN editing this and the next THEN dates and the series follow it and the paid stay`() {
        val write = editMonthly("s@2026-06", SeriesScope.THIS_AND_NEXT, edit.copy(dayOfMonth = 20))
            .getOrNull()

        assertNotNull(write)
        assertEquals(20, write.series?.dayOfMonth)
        assertTrue(write.upserts.all { it.date.day == 20 && it.date.month == it.occurrenceMonth!!.month })
        assertTrue(write.upserts.none { it.occurrenceMonth!! <= YearMonth(2026, 5) })
    }

    @Test
    fun `GIVEN a day beyond the month WHEN editing only one THEN it uses the last day and the series keeps its day`() {
        val write = editMonthly("s@2027-02", SeriesScope.THIS_ONLY, edit.copy(dayOfMonth = 31)).getOrNull()

        assertNotNull(write)
        assertEquals(LocalDate(2027, 2, 28), write.upserts.single().date)
        assertNull(write.series)
    }

    @Test
    fun `GIVEN a day out of range WHEN editing THEN fails`() {
        val result = editMonthly("s@2026-06", SeriesScope.THIS_ONLY, edit.copy(dayOfMonth = 32))

        assertEquals(FinanceError.InvalidDayOfMonth, result.errorOrNull())
    }

    @Test
    fun `GIVEN a paid occurrence WHEN stopping there THEN it stays and the next pending ones are deleted`() {
        val write = planStopRepeating(monthly, monthlyTransactions, "s@2026-05", accounts, TODAY, NOW).getOrNull()

        assertNotNull(write)
        assertEquals(LocalDate(2026, 5, 31), write.series?.endDate)
        assertEquals(
            monthlyTransactions.filter { it.occurrenceMonth!! >= YearMonth(2026, 6) }.map { it.id }.toSet(),
            write.deletedTransactionIds,
        )
        assertTrue(write.upserts.isEmpty())
    }

    @Test
    fun `GIVEN the last occurrence WHEN stopping there THEN the series ends with its month`() {
        val last = monthlyTransactions.maxBy { it.occurrenceMonth!! }

        val write = planStopRepeating(monthly, monthlyTransactions, last.id, accounts, TODAY, NOW).getOrNull()

        assertNotNull(write)
        assertEquals(last.occurrenceMonth!!.lastDay, write.series?.endDate)
        assertTrue(write.deletedTransactionIds.isEmpty())
    }

    @Test
    fun `GIVEN a series that already ends there WHEN stopping THEN there is nothing to change`() {
        val ended = monthly.copy(endDate = LocalDate(2026, 6, 30))
        val kept = monthlyTransactions.filter { it.occurrenceMonth!! <= YearMonth(2026, 6) }

        val result = planStopRepeating(ended, kept, "s@2026-06", accounts, TODAY, NOW)

        assertEquals(FinanceError.NoChange, result.errorOrNull())
    }

    @Test
    fun `GIVEN installments WHEN stopping THEN fails`() {
        val result = planStopRepeating(
            installments, installmentTransactions, installmentTransactions[1].id, accounts, TODAY, NOW,
        )

        assertEquals(FinanceError.InvalidSeriesLink, result.errorOrNull())
    }

    @Test
    fun `GIVEN a pending occurrence WHEN measuring THEN it counts what changes and what stays`() {
        val impact = seriesImpact(monthly, monthlyTransactions, "s@2026-05", accounts, TODAY)

        assertNotNull(impact)
        assertEquals(false, impact.thisOnly)
        assertEquals(1, impact.settledKept)
        assertEquals(12, impact.changeable)
        assertEquals(12, impact.nextPending)
        assertTrue(impact.canStop)
    }

    @Test
    fun `GIVEN a pending target WHEN measuring THEN only this is allowed and the count includes it`() {
        val impact = seriesImpact(monthly, monthlyTransactions, "s@2026-06", accounts, TODAY)

        assertNotNull(impact)
        assertTrue(impact.thisOnly)
        assertEquals(12, impact.changeable)
        assertEquals(11, impact.nextPending)
        assertEquals(0, impact.settledKept)
    }

    @Test
    fun `GIVEN an edit that sets only the amount WHEN applied THEN every other field keeps its value`() {
        val own = monthlyTransactions.last().copy(description = "Own", accountId = "b")
        val rows = monthlyTransactions.dropLast(1) + own

        val write = planOccurrenceEdit(
            monthly, rows, rows[2].id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = -7_000L),
            accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        val changed = write.upserts.single { it.id == own.id }
        assertEquals("Own", changed.description)
        assertEquals("b", changed.accountId)
        assertEquals(-7_000L, changed.amountCents)
        assertEquals("Old", write.series?.description)
        assertEquals("a", write.series?.accountId)
        assertEquals(-7_000L, write.series?.amountCents)
    }

    @Test
    fun `GIVEN installments WHEN counting the ones moved to a statement account THEN only pending reached ones count`() {
        val card = account("b", settleInstallmentsFrom = LocalDate(2026, 5, 1))
        val all = listOf(account("a"), card)
        val first = installmentTransactions.first().id
        val last = installmentTransactions.last().id

        fun count(target: String, scope: SeriesScope, account: String = "b") = installmentsMovingToStatement(
            installments, installmentTransactions, target, scope, account, all, TODAY,
        )

        assertEquals(2, count(first, SeriesScope.THIS_AND_NEXT))
        assertEquals(0, count(last, SeriesScope.THIS_ONLY))
        assertEquals(0, count(first, SeriesScope.THIS_AND_NEXT, account = "a"))
        val monthlyTarget = monthlyTransactions[3].id
        assertEquals(
            0,
            installmentsMovingToStatement(
                monthly, monthlyTransactions, monthlyTarget, SeriesScope.THIS_AND_NEXT, "b", all, TODAY,
            ),
        )
    }

    @Test
    fun `GIVEN an installment series WHEN measuring THEN it cannot stop`() {
        val impact = seriesImpact(installments, installmentTransactions, installmentTransactions[1].id, accounts, TODAY)

        assertNotNull(impact)
        assertEquals(false, impact.canStop)
    }
}
