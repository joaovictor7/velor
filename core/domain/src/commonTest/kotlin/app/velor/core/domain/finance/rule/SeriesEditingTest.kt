package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus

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
            if (it.occurrenceMonth!! <= YearMonth(2026, 5)) it.copy(settled = true) else it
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
            if (index == 0) it.copy(settled = true) else it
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
    fun `GIVEN a paid occurrence WHEN editing only this one THEN every field changes and it stays paid`() {
        val write = editMonthly("s@2026-05", SeriesScope.THIS_ONLY, edit.copy(amountCents = -4_000L)).getOrNull()

        assertNotNull(write)
        assertNull(write.series)
        val changed = write.upserts.single()
        assertEquals("New", changed.description)
        assertEquals("b", changed.accountId)
        assertEquals(-4_000L, changed.amountCents)
        assertEquals(monthlyTransactions.first { it.id == "s@2026-05" }.settled, changed.settled)
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN editing this and the next THEN the paid keep amount and account`() {
        val write = editMonthly("s@2026-05", SeriesScope.THIS_AND_NEXT, edit.copy(amountCents = -20_000L)).getOrNull()

        assertNotNull(write)
        val (paid, pending) = write.upserts.partition { it.occurrenceMonth!! <= YearMonth(2026, 5) }
        val before = monthlyTransactions.first { it.id == "s@2026-05" }
        assertEquals(
            listOf(before.copy(description = "New", categoryId = "other", excludedFromTotals = true, updatedAt = NOW)),
            paid,
        )
        assertEquals(12, pending.size)
        assertTrue(
            pending.all {
                it.amountCents == -20_000L && it.description == "New" && it.accountId == "b" && it.categoryId == "other"
            },
        )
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
    fun `GIVEN a paid occurrence WHEN editing only it with the amount or the day THEN it is accepted`() {
        listOf(OccurrenceEdit(description = "Fixed", amountCents = -1L), OccurrenceEdit(dayOfMonth = 3)).forEach {
            assertNotNull(editMonthly("s@2026-05", SeriesScope.THIS_ONLY, it).getOrNull())
        }
    }

    @Test
    fun `GIVEN an installment on the statement WHEN editing only its description THEN it is accepted`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10), account("b"))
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
    fun `GIVEN installments on the statement WHEN editing this and the next THEN the first keeps its account`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10), account("b"))
        val juneInstallments = planNewSeries(
            installments.copy(startDate = LocalDate(2026, 6, 10)), TODAY, FakeIdGenerator(), NOW,
        ).getOrNull()!!.upserts

        val write = planOccurrenceEdit(
            installments, juneInstallments, juneInstallments.first().id, SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(description = "Fixed", accountId = "b"), onStatement, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        val (first, others) = write.upserts.partition { it.id == juneInstallments.first().id }
        assertEquals(listOf(juneInstallments.first().copy(description = "Fixed", updatedAt = NOW)), first)
        assertEquals(3, others.size)
        assertTrue(others.all { it.accountId == "b" && it.description == "Fixed" })
    }

    @Test
    fun `GIVEN paid and pending occurrences WHEN editing the whole series THEN the paid keep the account`() {
        val write = editMonthly("s@2026-06", SeriesScope.WHOLE_SERIES).getOrNull()

        assertNotNull(write)
        val (paid, pending) = write.upserts.partition { it.occurrenceMonth!! <= YearMonth(2026, 5) }
        assertEquals(2, paid.size)
        assertEquals(12, pending.size)
        assertTrue(write.upserts.all { it.description == "New" && it.categoryId == "other" && it.excludedFromTotals })
        assertTrue(paid.all { it.accountId == "a" })
        assertTrue(pending.all { it.accountId == "b" })
        assertEquals("b", write.series?.accountId)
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
    fun `GIVEN an installment series WHEN changing the amount of one THEN only it changes and the total follows`() {
        val write = planOccurrenceEdit(
            installments, installmentTransactions, installmentTransactions[1].id, SeriesScope.THIS_ONLY,
            OccurrenceEdit(amountCents = -3_000L), accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(-3_000L, write.upserts.single().amountCents)
        assertEquals(-10_500L, write.series?.amountCents)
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
    fun `GIVEN an installment on the statement WHEN editing only it THEN it is accepted and stays paid`() {
        val onStatement = listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10), account("b"))
        val juneInstallments = planNewSeries(
            installments.copy(startDate = LocalDate(2026, 6, 10)), TODAY, FakeIdGenerator(), NOW,
        ).getOrNull()!!.upserts

        val write = planOccurrenceEdit(
            installments, juneInstallments, juneInstallments.first().id, SeriesScope.THIS_ONLY, edit, onStatement,
            TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(LocalDate(2026, 6, 10), write.upserts.single().date)
        assertTrue(write.upserts.single().settled)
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
        val pending = monthlyTransactions.map { it.copy(settled = false) }

        val write = planOccurrenceDeletion(
            monthly, pending, "s@2026-04", SeriesScope.THIS_AND_NEXT, accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertTrue(write.deleteSeries)
        assertEquals(pending.map { it.id }.toSet(), write.deletedTransactionIds)
    }

    @Test
    fun `GIVEN installments WHEN deleting one THEN the series keeps its count and the total is what is left`() {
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
        assertEquals(installments.installments, write.series?.installments)
        assertEquals(installmentTransactions.filterIndexed { i, _ -> i != 2 }.sumOf { it.amountCents }, write.series?.amountCents)
        assertEquals(setOf(installmentTransactions[2].id), write.deletedTransactionIds)
    }

    @Test
    fun `GIVEN installments WHEN deleting this and the next THEN does not shorten the series and the total follows`() {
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
        assertEquals(installments.installments, write.series?.installments)
        assertEquals(installmentTransactions.take(2).sumOf { it.amountCents }, write.series?.amountCents)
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
        assertEquals(-monthlyTransactions.filter { it.settled }.sumOf { it.amountCents }, impact.balanceChangeIfDeletedCents)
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
        val card = account("b", settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10)
        val all = listOf(account("a"), card)
        val first = installmentTransactions.first().id
        val last = installmentTransactions.last().id

        fun count(target: String, scope: SeriesScope, account: String = "b") = installmentsMovingToStatement(
            installments, installmentTransactions, target, scope, account, all, TODAY,
        ).count

        assertEquals(2, count(first, SeriesScope.THIS_AND_NEXT))
        assertEquals(0, count(last, SeriesScope.THIS_ONLY))
        assertEquals(0, count(first, SeriesScope.THIS_AND_NEXT, account = "a"))
        val monthlyTarget = monthlyTransactions[3].id
        assertEquals(
            0,
            installmentsMovingToStatement(
                monthly, monthlyTransactions, monthlyTarget, SeriesScope.THIS_AND_NEXT, "b", all, TODAY,
            ).count,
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
            .map { it.copy(accountId = accountId, settled = true) }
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
    fun `GIVEN installments all paid WHEN editing this and the next with only the day THEN fails as settled`() {
        val (plan, rows) = paidSeriesOn("a")

        val result = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 20), accounts, TODAY, NOW,
        )

        assertEquals(FinanceError.OccurrenceSettled, result.errorOrNull())
    }

    @Test
    fun `GIVEN installments all paid WHEN editing this and the next with only the exclusion THEN all take it`() {
        val (plan, rows) = paidSeriesOn("a")

        val write = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(excludedFromTotals = true), accounts,
            TODAY, NOW,
        ).getOrNull()

        assertEquals(rows.map { it.copy(excludedFromTotals = true, updatedAt = NOW) }, write?.upserts)
        assertEquals(true, write?.series?.excludedFromTotals)
    }

    @Test
    fun `GIVEN installments all paid WHEN editing this and the next with description and account THEN only the text`() {
        val (plan, rows) = paidSeriesOn("a")

        val write = planOccurrenceEdit(
            plan, rows, rows.first().id, SeriesScope.THIS_AND_NEXT,
            OccurrenceEdit(description = "New", accountId = "b"), accounts, TODAY, NOW,
        ).getOrNull()

        assertEquals(rows.map { it.copy(description = "New", updatedAt = NOW) }, write?.upserts)
        assertEquals("New", write?.series?.description)
        assertEquals("a", write?.series?.accountId)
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
        val allPaid = monthlyTransactions.map { it.copy(settled = true) }.filter { it.date <= TODAY }

        val write = planOccurrenceEdit(
            monthly, allPaid, allPaid.first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "b"), accounts,
            TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals("b", write.series?.accountId)
        assertTrue(write.upserts.isEmpty())
    }

    private val card = account("card", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)
    private val cardAccounts = listOf(card, account("plain"))

    private fun cardInstallment(
        date: LocalDate,
        settled: Boolean = false,
    ) = transaction(
        "i1", amountCents = -2_500L, date = date, settled = settled, accountId = "card", seriesId = "s",
        installmentNumber = 1,
    )

    private fun cardPlan(row: FinancialTransaction) = series(
        kind = SeriesKind.INSTALLMENT, amountCents = -5_000L, installments = 2, startDate = row.date,
        accountId = "card",
    )

    @Test
    fun `GIVEN an installment on a future statement WHEN moving only the account THEN it stays paid and the balance moves along`() {
        val row = cardInstallment(LocalDate(2026, 6, 25))
        val before = Ledger(cardAccounts, listOf(row), TODAY)
        assertEquals(-2_500L, before.balance("card"))

        val saved = planOccurrenceEdit(
            cardPlan(row), listOf(row), row.id, SeriesScope.THIS_ONLY, OccurrenceEdit(accountId = "plain"),
            cardAccounts, TODAY, NOW,
        ).getOrNull()!!.upserts.single()

        val after = Ledger(cardAccounts, listOf(saved), TODAY)
        assertEquals(LocalDate(2026, 6, 25), saved.date)
        assertTrue(saved.settled)
        assertEquals(0L, after.balance("card"))
        assertEquals(-2_500L, after.balance("plain"))
    }

    @Test
    fun `GIVEN a manually paid installment with a future date WHEN changing the date THEN it stays paid without the date check`() {
        val row = cardInstallment(LocalDate(2026, 6, 25), settled = true)
        val before = Ledger(cardAccounts, listOf(row), TODAY).balance("card")

        val saved = planOccurrenceEdit(
            cardPlan(row), listOf(row), row.id, SeriesScope.THIS_ONLY, OccurrenceEdit(date = LocalDate(2026, 6, 26)),
            cardAccounts, TODAY, NOW,
        ).getOrNull()!!.upserts.single()

        assertEquals(LocalDate(2026, 6, 26), saved.date)
        assertTrue(saved.settled)
        assertEquals(before, Ledger(cardAccounts, listOf(saved), TODAY).balance("card"))
    }

    @Test
    fun `GIVEN an installment on the statement WHEN moving the date to a future month THEN it is pending and follows that statement`() {
        val row = cardInstallment(LocalDate(2026, 6, 10))
        val plan = cardPlan(row)
        assertEquals(-2_500L, Ledger(cardAccounts, listOf(row), TODAY).balance("card"))
        val july = LocalDate(2026, 7, 10)

        val implicit = planOccurrenceEdit(
            plan, listOf(row), row.id, SeriesScope.THIS_ONLY, OccurrenceEdit(date = july), cardAccounts, TODAY, NOW,
        ).getOrNull()!!.upserts.single()
        val explicit = planOccurrenceEdit(
            plan, listOf(row), row.id, SeriesScope.THIS_ONLY, OccurrenceEdit(date = july, settled = false),
            cardAccounts, TODAY, NOW,
        ).getOrNull()!!.upserts.single()

        listOf(implicit, explicit).forEach { saved ->
            assertFalse(saved.settled)
            assertTrue(saved.autoSettle)
            assertEquals(0L, Ledger(cardAccounts, listOf(saved), TODAY).balance("card"))
            assertEquals(-2_500L, Ledger(cardAccounts, listOf(saved), LocalDate(2026, 7, 15)).balance("card"))
        }
    }

    @Test
    fun `GIVEN a pending installment WHEN the new date lands on the statement THEN the count sees the new date`() {
        val row = cardInstallment(LocalDate(2026, 7, 18))
        val plan = cardPlan(row)

        fun count(date: LocalDate?) = installmentsMovingToStatement(
            plan, listOf(row), row.id, SeriesScope.THIS_ONLY, "card", cardAccounts, TODAY, date,
        )

        val none = StatementMoves(count = 0, awaiting = false)
        assertEquals(none, count(null))
        assertEquals(StatementMoves(count = 0, awaiting = false, paidAfterAwaiting = 1), count(LocalDate(2026, 6, 10)))
        assertEquals(none, count(LocalDate(2026, 8, 10)))
    }

    @Test
    fun `GIVEN an occurrence taken to another month WHEN changing the day of this and the next THEN it stays in that month`() {
        val moved = monthlyTransactions.map {
            if (it.id == "s@2026-06") it.copy(date = LocalDate(2026, 7, 3)) else it
        }

        val write = planOccurrenceEdit(
            monthly, moved, "s@2026-06", SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 20), accounts, TODAY, NOW,
        ).getOrNull()!!

        assertEquals(LocalDate(2026, 7, 20), write.upserts.first { it.id == "s@2026-06" }.date)
        assertEquals(LocalDate(2026, 7, 20), write.upserts.first { it.id == "s@2026-07" }.date)
        val months = write.upserts.map { it.occurrenceMonth }
        assertEquals(months.toSet().size, months.size)
        val saved = moved.filter { it.occurrenceMonth!! < YearMonth(2026, 6) } + write.upserts
        val completed = write.series!!.occurrencesFrom(TODAY, FakeIdGenerator(), NOW, saved.map { it.occurrenceMonth!! }.toSet())
        assertTrue(completed.none { it.occurrenceMonth in months })
    }

    @Test
    fun `GIVEN a purchase total above the import ceiling WHEN editing an installment THEN fails and nothing is written`() {
        val huge = -FinanceLimits.MAX_AMOUNT_CENTS
        val second = installmentTransactions[1].id

        val one = planOccurrenceEdit(
            installments, installmentTransactions, second, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = huge),
            accounts, TODAY, NOW,
        )
        val fromHere = planOccurrenceEdit(
            installments, installmentTransactions, second, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = huge),
            accounts, TODAY, NOW,
        )

        assertEquals(FinanceError.AmountTooLarge, one.errorOrNull())
        assertEquals(FinanceError.AmountTooLarge, fromHere.errorOrNull())
    }

    @Test
    fun `GIVEN a shortened installment series WHEN changing one amount THEN the total is the sum of what is left`() {
        val left = installmentTransactions.take(2)

        val write = planOccurrenceEdit(
            installments, left, left[1].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -3_750L), accounts,
            TODAY, NOW,
        ).getOrNull()!!

        assertEquals(left[0].amountCents - 3_750L, write.series?.amountCents)
    }

    @Test
    fun `GIVEN a paid by hand occurrence WHEN moved to a future date THEN the payment follows what the plan writes`() {
        val paid = monthlyTransactions.first { it.settled }
        val future = TODAY.plus(20, DateTimeUnit.DAY)

        val payment = occurrencePaymentAfterEdit(paid, paid.accountId, future, null, accounts, TODAY)
        val written = planOccurrenceEdit(
            monthly, monthlyTransactions, paid.id, SeriesScope.THIS_ONLY, OccurrenceEdit(date = future), accounts,
            TODAY, NOW,
        ).getOrNull()!!.upserts.single()
        val turnedOff = occurrencePaymentAfterEdit(paid, paid.accountId, future, false, accounts, TODAY)

        assertEquals(OccurrencePayment.PAID, payment)
        assertTrue(written.settled)
        assertEquals(OccurrencePayment.PENDING, turnedOff)
    }

    // Yearly from April 2024, with 2024 and 2025 paid.
    private val yearly = series(kind = SeriesKind.YEARLY, startDate = LocalDate(2024, 4, 10), description = "Old")
    private val yearlyTransactions: List<FinancialTransaction> =
        planNewSeries(yearly, TODAY, FakeIdGenerator(), NOW).getOrNull()!!.upserts.map {
            if (it.occurrenceMonth!! <= YearMonth(2025, 4)) it.copy(settled = true) else it
        }

    private fun deleteYearly(targetId: String, scope: SeriesScope, rows: List<FinancialTransaction> = yearlyTransactions) =
        planOccurrenceDeletion(yearly, rows, targetId, scope, accounts, TODAY, NOW).getOrNull()

    @Test
    fun `GIVEN a yearly series WHEN deleting this and the next THEN it ends at the previous year and can be undone`() {
        val write = deleteYearly("s@2026-04", SeriesScope.THIS_AND_NEXT)

        assertNotNull(write)
        assertEquals(setOf("s@2026-04", "s@2027-04", "s@2028-04"), write.deletedTransactionIds)
        assertEquals(LocalDate(2025, 4, 30), write.series?.endDate)
        val inverse = write.inverse(yearly, yearlyTransactions, NOW)
        assertEquals(write.deletedTransactionIds, inverse.restoredTransactionIds)
        assertNull(inverse.series?.endDate)
    }

    @Test
    fun `GIVEN a yearly series with nothing paid WHEN deleting from the first THEN the series is deleted`() {
        val pending = yearlyTransactions.map { it.copy(settled = false) }

        val write = deleteYearly("s@2024-04", SeriesScope.THIS_AND_NEXT, pending)

        assertEquals(true, write?.deleteSeries)
        assertEquals(pending.map { it.id }.toSet(), write?.deletedTransactionIds)
    }

    @Test
    fun `GIVEN a paid first yearly one WHEN deleting from it THEN the paid stay and the series ends at its start`() {
        val write = deleteYearly("s@2024-04", SeriesScope.THIS_AND_NEXT)

        assertEquals(setOf("s@2026-04", "s@2027-04", "s@2028-04"), write?.deletedTransactionIds)
        assertEquals(yearly.startDate, write?.series?.endDate)
    }

    @Test
    fun `GIVEN the only yearly occurrence WHEN deleting it THEN the series stays only if another year is still ahead`() {
        val only = listOf(yearlyTransactions.first { it.id == "s@2026-04" })
        fun delete(end: LocalDate?) = planOccurrenceDeletion(
            yearly.copy(endDate = end), only, "s@2026-04", SeriesScope.THIS_ONLY, accounts, TODAY, NOW,
        ).getOrNull()?.deleteSeries

        assertEquals(false, delete(null))
        assertEquals(false, delete(LocalDate(2027, 4, 10)))
        assertEquals(true, delete(LocalDate(2027, 3, 31)))
    }

    @Test
    fun `GIVEN a yearly series WHEN stopping THEN next years go it cannot stop again and the undo restores it`() {
        val write = planStopRepeating(yearly, yearlyTransactions, "s@2026-04", accounts, TODAY, NOW).getOrNull()

        assertNotNull(write)
        assertEquals(setOf("s@2027-04", "s@2028-04"), write.deletedTransactionIds)
        assertEquals(LocalDate(2026, 4, 30), write.series?.endDate)
        val stopped = write.series!!
        val left = yearlyTransactions.filter { it.id !in write.deletedTransactionIds }
        assertTrue(seriesImpact(yearly, yearlyTransactions, "s@2026-04", accounts, TODAY)!!.canStop)
        assertFalse(seriesImpact(stopped, left, "s@2026-04", accounts, TODAY)!!.canStop)
        assertEquals(
            FinanceError.NoChange,
            planStopRepeating(stopped, left, "s@2026-04", accounts, TODAY, NOW).errorOrNull(),
        )
        assertTrue(stopped.occurrencesFrom(LocalDate(2030, 1, 1), FakeIdGenerator(), NOW, emptySet()).none {
            it.occurrenceMonth!! > YearMonth(2026, 4)
        })
        val inverse = write.inverse(yearly, yearlyTransactions, NOW)
        assertEquals(write.deletedTransactionIds, inverse.restoredTransactionIds)
        assertNull(inverse.series?.endDate)
    }

    @Test
    fun `GIVEN a new day WHEN editing this and the next years THEN the pending ones and the series follow it`() {
        val write = planOccurrenceEdit(
            yearly, yearlyTransactions, "s@2026-04", SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 20),
            accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertEquals(20, write.series?.dayOfMonth)
        assertEquals(
            listOf(LocalDate(2026, 4, 20), LocalDate(2027, 4, 20), LocalDate(2028, 4, 20)),
            write.upserts.map { it.date }.sorted(),
        )
    }

    @Test
    fun `GIVEN a new date WHEN editing only one year THEN just it moves`() {
        val write = planOccurrenceEdit(
            yearly, yearlyTransactions, "s@2026-04", SeriesScope.THIS_ONLY,
            OccurrenceEdit(date = LocalDate(2026, 7, 2)), accounts, TODAY, NOW,
        ).getOrNull()

        assertNotNull(write)
        assertNull(write.series)
        assertEquals(LocalDate(2026, 7, 2), write.upserts.single().date)
        assertEquals(YearMonth(2026, 4), write.upserts.single().occurrenceMonth)
    }

    private val openCard = account("open", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 20)

    @Test
    fun `GIVEN an installment paid by the statement WHEN moved to an open statement THEN it waits for it`() {
        val row = cardInstallment(LocalDate(2026, 6, 10))
        val all = cardAccounts + openCard

        val saved = planOccurrenceEdit(
            cardPlan(row), listOf(row), row.id, SeriesScope.THIS_ONLY, OccurrenceEdit(accountId = "open"),
            all, TODAY, NOW,
        ).getOrNull()!!.upserts.single()

        assertFalse(saved.settled)
        assertTrue(saved.autoSettle)
        assertTrue(Ledger(all, listOf(saved), TODAY).awaitsStatement(saved))
        assertEquals(-2_500L, Ledger(all, listOf(saved), LocalDate(2026, 6, 20)).balance("open"))
    }

    private val movingAccounts = listOf(
        account("plain"),
        openCard,
        account("closed", settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10),
        account("late", settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 28),
    )

    private fun parcelOn(accountId: String, month: Int) = transaction(
        "m$month", date = LocalDate(2026, month, 5), accountId = accountId, seriesId = "s",
        installmentNumber = month,
    )

    private fun moving(target: String, vararg rows: FinancialTransaction) = installmentsMovingToStatement(
        series(kind = SeriesKind.INSTALLMENT, installments = rows.size),
        rows.toList(), rows.first().id, SeriesScope.THIS_AND_NEXT, target, movingAccounts, TODAY,
    )

    @Test
    fun `GIVEN a pending installment WHEN moved to an open statement THEN it starts to wait`() {
        assertEquals(StatementMoves(count = 1, awaiting = true), moving("open", parcelOn("plain", 6)))
    }

    @Test
    fun `GIVEN a pending installment WHEN moved to a closed statement THEN it joins as paid`() {
        assertEquals(StatementMoves(count = 1, awaiting = false), moving("closed", parcelOn("plain", 6)))
    }

    @Test
    fun `GIVEN closed and open months WHEN moved together THEN both count and one of them waits`() {
        val moves = moving("late", parcelOn("plain", 5), parcelOn("plain", 6))

        assertEquals(StatementMoves(count = 2, awaiting = true), moves)
    }

    @Test
    fun `GIVEN a future installment WHEN moved to a statement THEN it does not count`() {
        assertEquals(StatementMoves(count = 0, awaiting = false), moving("open", parcelOn("plain", 7)))
    }

    @Test
    fun `GIVEN an installment already waiting WHEN moved to another open statement THEN it does not count`() {
        assertEquals(StatementMoves(count = 0, awaiting = false), moving("open", parcelOn("late", 6)))
    }

    @Test
    fun `GIVEN waiting installments WHEN the new statement has closed THEN they are counted as paid after waiting`() {
        assertEquals(
            StatementMoves(count = 0, awaiting = false, paidAfterAwaiting = 1),
            moving("closed", parcelOn("late", 6), parcelOn("late", 7)),
        )
    }

    @Test
    fun `GIVEN pending and waiting installments WHEN moved to a closed statement THEN each is counted apart`() {
        assertEquals(
            StatementMoves(count = 1, awaiting = false, paidAfterAwaiting = 1),
            moving("closed", parcelOn("plain", 5), parcelOn("late", 6)),
        )
    }
}
