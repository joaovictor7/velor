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
    fun `GIVEN paid and pending occurrences WHEN editing this and the next THEN each field reaches its own range`() {
        val write = editMonthly("s@2026-05", SeriesScope.THIS_AND_NEXT, edit.copy(amountCents = -20_000L)).getOrNull()

        assertNotNull(write)
        assertTrue(write.upserts.none { it.occurrenceMonth!! < YearMonth(2026, 5) })
        assertEquals(13, write.upserts.size)
        val may = write.upserts.first { it.id == "s@2026-05" }
        val before = monthlyTransactions.first { it.id == "s@2026-05" }
        assertEquals("New", may.description)
        assertEquals("other", may.categoryId)
        assertEquals(before.amountCents, may.amountCents)
        assertEquals(before.accountId, may.accountId)
        assertEquals(before.date, may.date)
        assertEquals(before.settledOn, may.settledOn)
        assertEquals(before.excludedFromTotals, may.excludedFromTotals)
        val pending = write.upserts.filter { it.occurrenceMonth!! >= YearMonth(2026, 6) }
        assertEquals(12, pending.size)
        assertTrue(pending.all { it.amountCents == -20_000L && it.description == "New" && it.accountId == "b" })
        assertEquals(-20_000L, write.series?.amountCents)
        assertEquals("New", write.series?.description)
    }

    @Test
    fun `GIVEN an edit of only the amount WHEN editing this and the next THEN no paid one is touched`() {
        val write = editMonthly("s@2026-05", SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = -20_000L))
            .getOrNull()

        assertNotNull(write)
        assertEquals(12, write.upserts.size)
        assertTrue(write.upserts.none { it.occurrenceMonth!! <= YearMonth(2026, 5) })
        assertEquals(-20_000L, write.series?.amountCents)
    }

    @Test
    fun `GIVEN a paid occurrence WHEN editing only description and category THEN only those change`() {
        val write = editMonthly(
            "s@2026-05", SeriesScope.THIS_ONLY, OccurrenceEdit(description = "Fixed", categoryId = "other"),
        ).getOrNull()

        assertNotNull(write)
        assertNull(write.series)
        val changed = write.upserts.single()
        val before = monthlyTransactions.first { it.id == "s@2026-05" }
        assertEquals(before.copy(description = "Fixed", categoryId = "other", updatedAt = NOW), changed)
    }

    @Test
    fun `GIVEN a paid occurrence WHEN editing only it with the amount or the day THEN fails`() {
        listOf(OccurrenceEdit(description = "Fixed", amountCents = -1L), OccurrenceEdit(dayOfMonth = 3)).forEach {
            assertEquals(FinanceError.OccurrenceSettled, editMonthly("s@2026-05", SeriesScope.THIS_ONLY, it).errorOrNull())
        }
    }

    @Test
    fun `GIVEN an installment on the statement WHEN editing only its description THEN it is accepted`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1)), account("b"))
        val juneInstallments = planNewSeries(
            installments.copy(startDate = LocalDate(2026, 6, 10)), TODAY, FakeIdGenerator(), NOW,
        ).getOrNull()!!.upserts

        val write = planOccurrenceEdit(
            installments, juneInstallments, juneInstallments.first().id, SeriesScope.THIS_ONLY,
            OccurrenceEdit(description = "Fixed"), onStatement, TODAY, NOW,
        ).getOrNull()

        assertEquals("Fixed", write?.upserts?.single()?.description)
    }

    @Test
    fun `GIVEN installments on the statement WHEN editing this and the next THEN they take only description and category`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1)), account("b"))
        val juneInstallments = planNewSeries(
            installments.copy(startDate = LocalDate(2026, 6, 10)), TODAY, FakeIdGenerator(), NOW,
        ).getOrNull()!!.upserts

        val write = planOccurrenceEdit(
            installments, juneInstallments, juneInstallments.first().id, SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(description = "Fixed", accountId = "b"), onStatement, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        val first = write.upserts.first { it.id == juneInstallments.first().id }
        assertEquals("Fixed", first.description)
        assertEquals("a", first.accountId)
        assertTrue(write.upserts.filter { it.id != first.id }.all { it.accountId == "b" })
    }

    @Test
    fun `GIVEN the whole series scope WHEN editing THEN fails as not an edit scope`() {
        assertEquals(
            FinanceError.InvalidSeriesLink,
            editMonthly("s@2026-06", SeriesScope.WHOLE_SERIES).errorOrNull(),
        )
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN deleting the whole series THEN everything goes and the series is deleted`() {
        val write = deleteMonthly("s@2026-06", SeriesScope.WHOLE_SERIES).getOrNull()

        assertNotNull(write)
        assertTrue(write.deleteSeries)
        assertEquals(monthlyTransactions.map { it.id }.toSet(), write.deletedTransactionIds)
        assertEquals(setOf("s@2026-04", "s@2026-05"), write.deletedTransactionIds.filter { it < "s@2026-06" }.toSet())
    }

    @Test
    fun `GIVEN a paid target WHEN deleting the whole series THEN it is allowed and the inverse restores every row`() {
        val write = deleteMonthly("s@2026-05", SeriesScope.WHOLE_SERIES).getOrNull()

        assertNotNull(write)
        val inverse = write.inverse(monthly, monthlyTransactions, NOW)
        assertTrue(inverse.restoreSeries)
        assertEquals(write.deletedTransactionIds, inverse.restoredTransactionIds)
        assertEquals(monthly.endDate, inverse.series?.endDate)
    }

    @Test
    fun `GIVEN installments with paid ones WHEN deleting the whole series THEN all installments go`() {
        val write = planOccurrenceDeletion(
            installments, installmentTransactions, installmentTransactions[0].id, SeriesScope.WHOLE_SERIES,
            accounts, TODAY, NOW,
        ).getOrNull()

        assertEquals(installmentTransactions.map { it.id }.toSet(), write?.deletedTransactionIds)
        assertEquals(true, write?.deleteSeries)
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
        assertEquals(1, impact.settledInRange)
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
        assertEquals(0, impact.settledInRange)
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN measuring THEN the whole series counts with the paid ones and the balance`() {
        val impact = seriesImpact(monthly, monthlyTransactions, "s@2026-06", accounts, TODAY)

        assertNotNull(impact)
        assertEquals(monthlyTransactions.size, impact.seriesCount)
        assertEquals(2, impact.seriesSettled)
        assertEquals(-monthlyTransactions.filter { it.settledOn != null }.sumOf { it.amountCents }, impact.balanceChangeIfDeletedCents)
    }

    @Test
    fun `GIVEN a paid target WHEN measuring THEN only this is not for deleting but the paid ones count in the range`() {
        val impact = seriesImpact(monthly, monthlyTransactions, "s@2026-05", accounts, TODAY)

        assertNotNull(impact)
        assertEquals(false, impact.thisOnly)
        assertEquals(1, impact.settledInRange)
        assertEquals(12, impact.changeable)
    }

    @Test
    fun `GIVEN an impact WHEN reaching THIS_AND_NEXT THEN paid ones count only for description or category`() {
        val impact = seriesImpact(monthly, monthlyTransactions, "s@2026-05", accounts, TODAY)!!

        assertEquals(SeriesEditReach(12, 0), impact.editReach(SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = 1L)))
        assertEquals(
            SeriesEditReach(12, 1),
            impact.editReach(SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = 1L, categoryId = "x")),
        )
        assertEquals(SeriesEditReach(0, 0), impact.editReach(SeriesScope.THIS_AND_NEXT, OccurrenceEdit()))
        assertEquals(SeriesEditReach(12, 1), impact.fullReach(SeriesScope.THIS_AND_NEXT))
    }

    @Test
    fun `GIVEN an impact WHEN reaching THIS_ONLY THEN a paid target takes only description and category`() {
        val paid = seriesImpact(monthly, monthlyTransactions, "s@2026-05", accounts, TODAY)!!
        val pending = seriesImpact(monthly, monthlyTransactions, "s@2026-06", accounts, TODAY)!!

        assertEquals(SeriesEditReach(0, 1), paid.editReach(SeriesScope.THIS_ONLY, OccurrenceEdit(description = "x")))
        assertEquals(SeriesEditReach(0, 0), paid.editReach(SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = 1L)))
        assertEquals(SeriesEditReach(1, 0), pending.editReach(SeriesScope.THIS_ONLY, OccurrenceEdit(description = "x")))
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

    private fun paidSeriesOn(accountId: String) = series(
        kind = SeriesKind.INSTALLMENT,
        amountCents = -30_000L,
        installments = 3,
        startDate = LocalDate(2026, 4, 10),
        accountId = accountId,
    ).let { plan ->
        plan to planNewSeries(plan, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts
            .map { it.copy(accountId = accountId, settledOn = it.date) }
    }

    @Test
    fun `GIVEN paid installments on an account outside the total WHEN measuring THEN the total does not change but the account does`() {
        val outside = listOf(account("a", openingBalanceCents = 100_000L, includeInTotal = false), account("b"))
        val (plan, rows) = paidSeriesOn("a")

        val impact = seriesImpact(plan, rows, rows.first().id, outside, TODAY)

        assertNotNull(impact)
        assertEquals(3, impact.seriesSettled)
        assertEquals(0L, impact.balanceChangeIfDeletedCents)
        assertEquals(30_000L, impact.balanceChangeOutsideTotalCents)
    }

    @Test
    fun `GIVEN a series whose currency differs from its account WHEN measuring THEN the account currency is used`() {
        val inDollars = listOf(account("a", openingBalanceCents = 100_000L, currency = "USD"), account("b"))
        val (plan, rows) = paidSeriesOn("a")

        val impact = seriesImpact(plan, rows, rows.first().id, inDollars, TODAY)

        assertNotNull(impact)
        assertEquals("BRL", plan.currency)
        assertEquals(30_000L, impact.balanceChangeIfDeletedCents)
    }

    @Test
    fun `GIVEN paid installments on an archived account WHEN measuring THEN the total does not change but the account does`() {
        val archived = listOf(account("a", openingBalanceCents = 100_000L, archived = true), account("b"))
        val (plan, rows) = paidSeriesOn("a")

        val impact = seriesImpact(plan, rows, rows.first().id, archived, TODAY)

        assertNotNull(impact)
        assertEquals(0L, impact.balanceChangeIfDeletedCents)
        assertEquals(30_000L, impact.balanceChangeOutsideTotalCents)
    }

    @Test
    fun `GIVEN paid installments on an account that counts WHEN measuring THEN only the total changes`() {
        val (plan, rows) = paidSeriesOn("a")

        val impact = seriesImpact(plan, rows, rows.first().id, accounts, TODAY)

        assertNotNull(impact)
        assertEquals(30_000L, impact.balanceChangeIfDeletedCents)
        assertEquals(0L, impact.balanceChangeOutsideTotalCents)
    }

    @Test
    fun `GIVEN paid installments split between a counting and an outside account WHEN measuring THEN both changes are reported`() {
        val mixed = listOf(account("a"), account("b", includeInTotal = false))
        val (plan, rows) = paidSeriesOn("a")
        val split = rows.mapIndexed { index, row -> if (index == 2) row.copy(accountId = "b") else row }

        val impact = seriesImpact(plan, split, split.first().id, mixed, TODAY)

        assertNotNull(impact)
        assertEquals(20_000L, impact.balanceChangeIfDeletedCents)
        assertEquals(10_000L, impact.balanceChangeOutsideTotalCents)
    }

    @Test
    fun `GIVEN a series with nothing paid on an outside account WHEN measuring THEN no balance changes`() {
        val outside = listOf(account("a", includeInTotal = false), account("b"))
        val plan = series(kind = SeriesKind.INSTALLMENT, amountCents = -30_000L, installments = 3, startDate = LocalDate(2026, 8, 10))
        val rows = planNewSeries(plan, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts

        val impact = seriesImpact(plan, rows, rows.first().id, outside, TODAY)

        assertNotNull(impact)
        assertEquals(0L, impact.balanceChangeIfDeletedCents)
        assertEquals(0L, impact.balanceChangeOutsideTotalCents)
    }

    @Test
    fun `GIVEN installments all paid WHEN editing this and the next with only the account THEN fails as settled`() {
        val (plan, rows) = paidSeriesOn("a")

        val result = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "b"), accounts, TODAY, NOW,
        )

        assertEquals(FinanceError.OccurrenceSettled, result.errorOrNull())
    }

    @Test
    fun `GIVEN installments all paid WHEN editing this and the next with only the day or the exclusion THEN fails as settled`() {
        val (plan, rows) = paidSeriesOn("a")

        val day = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 20), accounts, TODAY, NOW,
        )
        val excluded = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(excludedFromTotals = true), accounts,
            TODAY, NOW,
        )

        assertEquals(FinanceError.OccurrenceSettled, day.errorOrNull())
        assertEquals(FinanceError.OccurrenceSettled, excluded.errorOrNull())
    }

    @Test
    fun `GIVEN installments all paid WHEN editing this and the next with the description THEN the paid ones take it`() {
        val (plan, rows) = paidSeriesOn("a")

        val write = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(description = "New", accountId = "b"), accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(3, write.upserts.size)
        assertTrue(write.upserts.all { it.description == "New" && it.accountId == "a" })
    }

    @Test
    fun `GIVEN installments with a pending one WHEN editing this and the next with only the account THEN the pending one moves`() {
        val write = planOccurrenceEdit(
            installments, installmentTransactions, installmentTransactions.first().id, SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(accountId = "b"), accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(installmentTransactions.drop(1).map { it.id }, write.upserts.map { it.id })
    }

    @Test
    fun `GIVEN a monthly series all paid so far WHEN editing this and the next with only the account THEN the series is saved for the next ones`() {
        val allPaid = monthlyTransactions.map { it.copy(settledOn = it.date) }.filter { it.date <= TODAY }

        val write = planOccurrenceEdit(
            monthly, allPaid, allPaid.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "b"), accounts,
            TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals("b", write.series?.accountId)
        assertTrue(write.upserts.isEmpty())
    }
}
