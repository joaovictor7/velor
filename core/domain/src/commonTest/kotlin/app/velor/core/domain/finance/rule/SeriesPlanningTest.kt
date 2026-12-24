package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.series
import app.velor.core.testing.BaseTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.datetime.plus

class SeriesPlanningTest : BaseTest() {

    private fun installmentSeries(total: Long, count: Int, start: LocalDate) =
        series(kind = SeriesKind.INSTALLMENT, amountCents = total, installments = count, startDate = start)

    private fun plan(series: TransactionSeries) =
        planNewSeries(series, TODAY, FakeIdGenerator(), NOW)

    @Test
    fun `GIVEN 100 in 3 installments WHEN splitting THEN the first part gets the extra cent`() {
        assertEquals(listOf(-3_334L, -3_333L, -3_333L), splitInstallments(-10_000L, 3).getOrNull())
    }

    @Test
    fun `GIVEN a purchase on day thirty one WHEN dating installments THEN short months use their last day and the day returns`() {
        val purchase = LocalDate(2026, 1, 31)

        assertEquals(
            listOf(LocalDate(2026, 1, 31), LocalDate(2026, 2, 28), LocalDate(2026, 3, 31), LocalDate(2026, 4, 30)),
            (1..4).map { installmentDate(purchase, it) },
        )
    }

    @Test
    fun `GIVEN a split WHEN adding the parts THEN they equal the total`() {
        val parts = splitInstallments(-100_001L, 7).getOrNull()

        assertNotNull(parts)
        assertEquals(7, parts.size)
        assertEquals(-100_001L, parts.sum())
    }

    @Test
    fun `GIVEN installment counts at and beyond the limits WHEN splitting THEN only 2 to 99 are accepted`() {
        assertEquals(FinanceError.InvalidInstallmentCount, splitInstallments(-10_000L, 1).errorOrNull())
        assertEquals(2, splitInstallments(-10_000L, 2).getOrNull()?.size)
        assertEquals(99, splitInstallments(-100_000L, 99).getOrNull()?.size)
        assertEquals(FinanceError.InvalidInstallmentCount, splitInstallments(-100_000L, 100).errorOrNull())
    }

    @Test
    fun `GIVEN a total smaller than the number of installments WHEN splitting THEN fails`() {
        assertEquals(FinanceError.AmountTooSmallForInstallments, splitInstallments(-2L, 3).errorOrNull())
        assertEquals(listOf(-1L, -1L, -1L), splitInstallments(-3L, 3).getOrNull())
    }

    @Test
    fun `GIVEN day 31 WHEN placing it in short months THEN uses the last day of the month`() {
        assertEquals(LocalDate(2026, 2, 28), dateInMonth(YearMonth(2026, 2), 31))
        assertEquals(LocalDate(2028, 2, 29), dateInMonth(YearMonth(2028, 2), 31))
        assertEquals(LocalDate(2026, 4, 30), dateInMonth(YearMonth(2026, 4), 31))
        assertEquals(LocalDate(2026, 3, 31), dateInMonth(YearMonth(2026, 3), 31))
    }

    @Test
    fun `GIVEN installments starting on January 31 WHEN planning THEN each one keeps day 31 or the last day`() {
        val write = plan(installmentSeries(-30_000L, 4, LocalDate(2026, 1, 31))).getOrNull()

        assertNotNull(write)
        assertEquals(
            listOf(
                LocalDate(2026, 1, 31),
                LocalDate(2026, 2, 28),
                LocalDate(2026, 3, 31),
                LocalDate(2026, 4, 30),
            ),
            write.upserts.map { it.date },
        )
        assertEquals(listOf(1, 2, 3, 4), write.upserts.map { it.installmentNumber })
    }

    @Test
    fun `GIVEN a leap year WHEN planning installments on day 30 THEN February ends on the 29th`() {
        val write = plan(installmentSeries(-20_000L, 2, LocalDate(2028, 1, 30))).getOrNull()

        assertEquals(LocalDate(2028, 2, 29), write?.upserts?.last()?.date)
    }

    @Test
    fun `GIVEN a valid installment series WHEN planning THEN builds expense installments that add up to the total`() {
        val write = plan(installmentSeries(-10_000L, 3, LocalDate(2026, 6, 10))).getOrNull()

        assertNotNull(write)
        assertEquals(listOf(-3_334L, -3_333L, -3_333L), write.upserts.map { it.amountCents })
        assertTrue(write.upserts.all { it.type == TransactionType.EXPENSE && it.seriesId == "s" })
        assertEquals(3, write.upserts.map { it.id }.toSet().size)
    }

    @Test
    fun `GIVEN an installment series WHEN the total is positive or the count invalid THEN planning fails`() {
        assertEquals(
            FinanceError.InstallmentMustBeExpense,
            plan(installmentSeries(10_000L, 3, TODAY)).errorOrNull(),
        )
        assertEquals(
            FinanceError.InvalidInstallmentCount,
            plan(installmentSeries(-10_000L, 1, TODAY)).errorOrNull(),
        )
        assertEquals(
            FinanceError.AmountTooSmallForInstallments,
            plan(installmentSeries(-2L, 3, TODAY)).errorOrNull(),
        )
    }

    @Test
    fun `GIVEN a monthly series that started in the past WHEN planning THEN generates from the start month to today plus 11`() {
        val write = plan(series(startDate = LocalDate(2026, 3, 10))).getOrNull()

        assertNotNull(write)
        assertEquals(15, write.upserts.size)
        assertEquals(YearMonth(2026, 3), write.upserts.first().occurrenceMonth)
        assertEquals(YearMonth(2027, 5), write.upserts.last().occurrenceMonth)
        assertTrue(write.upserts.all { it.date.day == 10 })
    }

    @Test
    fun `GIVEN a monthly series starting next month WHEN planning THEN the horizon still ends at current month plus 11`() {
        val write = plan(series(startDate = LocalDate(2026, 9, 5))).getOrNull()

        assertEquals(9, write?.upserts?.size)
        assertEquals(YearMonth(2026, 9), write?.upserts?.first()?.occurrenceMonth)
    }

    @Test
    fun `GIVEN a monthly series starting beyond the horizon WHEN planning THEN generates at least the first`() {
        val write = plan(series(startDate = LocalDate(2028, 1, 5))).getOrNull()

        assertEquals(listOf(YearMonth(2028, 1)), write?.upserts?.map { it.occurrenceMonth })
        assertEquals(LocalDate(2028, 1, 5), write?.upserts?.single()?.date)
    }

    @Test
    fun `GIVEN a monthly series starting in the past WHEN counting THEN overdue ones exclude the first when paid`() {
        val start = LocalDate(2026, 3, 10)

        assertEquals(4, overdueOnMonthlyCreation(start, TODAY, firstSettled = false, kind = SeriesKind.MONTHLY))
        assertEquals(3, overdueOnMonthlyCreation(start, TODAY, firstSettled = true, kind = SeriesKind.MONTHLY))
        assertEquals(0, overdueOnMonthlyCreation(TODAY, TODAY, firstSettled = false, kind = SeriesKind.MONTHLY))
        val future = LocalDate(2026, 9, 1)
        assertEquals(0, overdueOnMonthlyCreation(future, TODAY, firstSettled = false, kind = SeriesKind.MONTHLY))
    }

    @Test
    fun `GIVEN the count of overdue WHEN planning the same series THEN it matches the pending past rows`() {
        val start = LocalDate(2026, 1, 31)
        val write = plan(series(startDate = start)).getOrNull()

        val past = write?.upserts?.count { it.date < TODAY }

        assertEquals(past, overdueOnMonthlyCreation(start, TODAY, firstSettled = false, kind = SeriesKind.MONTHLY))
    }

    @Test
    fun `GIVEN a monthly start older than the limit WHEN planning THEN it is refused and the limit itself is accepted`() {
        val earliest = earliestMonthlyStart(TODAY)

        assertEquals(LocalDate(2021, 6, 1), earliest)
        val dayBefore = earliest.minus(1, DateTimeUnit.DAY)
        assertEquals(FinanceError.MonthlyStartTooOld, plan(series(startDate = dayBefore)).errorOrNull())
        assertNotNull(plan(series(startDate = earliest)).getOrNull())
    }

    @Test
    fun `GIVEN months already created WHEN generating THEN only the missing ones come`() {
        val monthly = series(startDate = LocalDate(2026, 3, 10))

        val rows = monthly.occurrencesFrom(
            TODAY, FakeIdGenerator(), NOW, existing = setOf(YearMonth(2026, 3), YearMonth(2026, 4)),
        )

        assertEquals(YearMonth(2026, 5), rows.first().occurrenceMonth)
        assertEquals(13, rows.size)
    }

    @Test
    fun `GIVEN a monthly series with an end date WHEN planning THEN stops at the end date`() {
        val write = plan(series(startDate = LocalDate(2026, 3, 10), endDate = LocalDate(2026, 8, 31))).getOrNull()

        assertEquals(6, write?.upserts?.size)
        assertEquals(YearMonth(2026, 8), write?.upserts?.last()?.occurrenceMonth)
    }

    @Test
    fun `GIVEN an end date before the day of the last month WHEN planning THEN that month is left out`() {
        val write = plan(series(startDate = LocalDate(2026, 3, 20), endDate = LocalDate(2026, 5, 19))).getOrNull()

        assertEquals(listOf(YearMonth(2026, 3), YearMonth(2026, 4)), write?.upserts?.map { it.occurrenceMonth })
    }

    @Test
    fun `GIVEN a monthly series on day 31 WHEN planning THEN February uses the last day`() {
        val write = plan(series(startDate = LocalDate(2026, 1, 31))).getOrNull()

        assertEquals(LocalDate(2026, 2, 28), write?.upserts?.first { it.occurrenceMonth == YearMonth(2026, 2) }?.date)
    }

    @Test
    fun `GIVEN the same monthly series generated twice WHEN comparing ids THEN they match the derived occurrence id`() {
        val monthly = series(startDate = LocalDate(2026, 5, 10))
        val first = monthly.occurrencesFrom(TODAY, FakeIdGenerator(), NOW)
        val second = monthly.occurrencesFrom(TODAY, FakeIdGenerator(), NOW)

        assertEquals(first.map { it.id }, second.map { it.id })
        assertEquals("s@2026-05", first.first().id)
    }

    @Test
    fun `GIVEN monthly occurrences WHEN planning THEN positive amounts are income and negative are expense`() {
        assertEquals(
            TransactionType.INCOME,
            plan(series(amountCents = 5_000L)).getOrNull()?.upserts?.first()?.type,
        )
        assertEquals(
            TransactionType.EXPENSE,
            plan(series(amountCents = -5_000L)).getOrNull()?.upserts?.first()?.type,
        )
    }

    @Test
    fun `GIVEN an installment series WHEN generating monthly occurrences THEN returns nothing`() {
        assertTrue(installmentSeries(-10_000L, 3, TODAY).occurrencesFrom(TODAY, FakeIdGenerator(), NOW).isEmpty())
    }

    @Test
    fun `GIVEN invalid series WHEN validating THEN reports the first broken rule`() {
        assertEquals(FinanceError.ZeroAmount, series(amountCents = 0L).validated().errorOrNull())
        assertEquals(
            FinanceError.DescriptionTooLong,
            series(description = "x".repeat(121)).validated().errorOrNull(),
        )
        assertEquals(FinanceError.InvalidDayOfMonth, series(dayOfMonth = 0).validated().errorOrNull())
        assertEquals(FinanceError.InvalidDayOfMonth, series(dayOfMonth = 32).validated().errorOrNull())
        assertEquals(
            FinanceError.EndBeforeStart,
            series(startDate = TODAY, endDate = LocalDate(2026, 6, 14)).validated().errorOrNull(),
        )
        assertEquals(FinanceError.InvalidInstallmentCount, series(installments = 3).validated().errorOrNull())
    }

    private fun yearly(start: LocalDate, endDate: LocalDate? = null) =
        series(kind = SeriesKind.YEARLY, startDate = start, endDate = endDate)

    private fun monthsOf(series: TransactionSeries, today: LocalDate = TODAY, existing: Set<YearMonth> = emptySet()) =
        series.occurrencesFrom(today, FakeIdGenerator(), NOW, existing).map { it.occurrenceMonth }

    @Test
    fun `GIVEN a yearly series started in the past WHEN planning THEN there is one per year up to the two next ones`() {
        val write = plan(yearly(LocalDate(2024, 3, 10))).getOrNull()

        assertEquals(
            listOf(
                LocalDate(2024, 3, 10), LocalDate(2025, 3, 10), LocalDate(2026, 3, 10), LocalDate(2027, 3, 10),
                LocalDate(2028, 3, 10),
            ),
            write?.upserts?.map { it.date },
        )
    }

    @Test
    fun `GIVEN a yearly series starting today or ahead WHEN planning THEN only the needed years are created`() {
        assertEquals(listOf(YearMonth(2026, 6), YearMonth(2027, 6), YearMonth(2028, 6)), monthsOf(yearly(TODAY)))
        assertEquals(listOf(YearMonth(2026, 9), YearMonth(2027, 9)), monthsOf(yearly(LocalDate(2026, 9, 5))))
        assertEquals(listOf(YearMonth(2028, 1)), monthsOf(yearly(LocalDate(2028, 1, 5))))
    }

    @Test
    fun `GIVEN any yearly start WHEN planning THEN there is always an occurrence after today`() {
        val starts = listOf(
            LocalDate(2021, 6, 1), LocalDate(2024, 6, 15), LocalDate(2024, 6, 16), LocalDate(2025, 5, 31),
            LocalDate(2025, 7, 1), LocalDate(2026, 6, 14), TODAY, LocalDate(2026, 6, 16),
        )

        starts.forEach { start ->
            val dates = plan(yearly(start)).getOrNull()?.upserts?.map { it.date }.orEmpty()
            assertTrue(dates.any { it > TODAY }, "no future occurrence for $start")
        }
    }

    @Test
    fun `GIVEN a monthly series WHEN generating THEN every month from the start to today plus 11 comes`() {
        val months = monthsOf(series(startDate = LocalDate(2026, 3, 10)))

        assertEquals((0..14).map { YearMonth(2026, 3).plus(it, DateTimeUnit.MONTH) }, months)
    }

    @Test
    fun `GIVEN a yearly series on February 29 WHEN generating THEN common years use the 28th and the leap one the 29th`() {
        val leap = yearly(LocalDate(2024, 2, 29))

        val dates = leap.occurrencesFrom(LocalDate(2027, 6, 15), FakeIdGenerator(), NOW).map { it.date }

        assertEquals(
            listOf(
                LocalDate(2024, 2, 29), LocalDate(2025, 2, 28), LocalDate(2026, 2, 28), LocalDate(2027, 2, 28),
                LocalDate(2028, 2, 29), LocalDate(2029, 2, 28),
            ),
            dates,
        )
    }

    @Test
    fun `GIVEN a yearly series already created WHEN the year turns THEN only the new one comes once`() {
        val series = yearly(LocalDate(2025, 1, 15))
        val existing = setOf(YearMonth(2025, 1), YearMonth(2026, 1), YearMonth(2027, 1), YearMonth(2028, 1))

        assertEquals(emptyList(), monthsOf(series, LocalDate(2026, 12, 31), existing))
        assertEquals(listOf(YearMonth(2029, 1)), monthsOf(series, LocalDate(2027, 1, 1), existing))
        assertEquals(emptyList(), monthsOf(series, LocalDate(2027, 1, 1), existing + YearMonth(2029, 1)))
    }

    @Test
    fun `GIVEN a yearly occurrence deleted WHEN completing THEN its month is skipped`() {
        val existing = setOf(YearMonth(2024, 3), YearMonth(2026, 3))

        assertEquals(
            listOf(YearMonth(2025, 3), YearMonth(2027, 3), YearMonth(2028, 3)),
            monthsOf(yearly(LocalDate(2024, 3, 10)), existing = existing),
        )
    }

    @Test
    fun `GIVEN an ended yearly series WHEN completing THEN nothing beyond the end comes`() {
        val ended = yearly(LocalDate(2025, 3, 10), endDate = LocalDate(2026, 3, 31))
        val existing = setOf(YearMonth(2025, 3), YearMonth(2026, 3))

        assertEquals(emptyList(), monthsOf(ended, LocalDate(2030, 1, 1), existing))
    }

    @Test
    fun `GIVEN a yearly start at the 60 month limit WHEN planning THEN the limit is accepted and the day before is not`() {
        val earliest = earliestMonthlyStart(TODAY)

        assertEquals(8, plan(yearly(earliest)).getOrNull()?.upserts?.size)
        assertEquals(
            FinanceError.MonthlyStartTooOld,
            plan(yearly(earliest.minus(1, DateTimeUnit.DAY))).errorOrNull(),
        )
    }

    @Test
    fun `GIVEN a yearly start WHEN counting overdue THEN the first is left out only when paid`() {
        val kind = SeriesKind.YEARLY

        assertEquals(6, overdueOnMonthlyCreation(LocalDate(2021, 6, 1), TODAY, false, kind))
        assertEquals(5, overdueOnMonthlyCreation(LocalDate(2021, 6, 1), TODAY, true, kind))
        assertEquals(3, overdueOnMonthlyCreation(LocalDate(2024, 3, 10), TODAY, false, kind))
        assertEquals(2, overdueOnMonthlyCreation(LocalDate(2024, 3, 10), TODAY, true, kind))
        assertEquals(0, overdueOnMonthlyCreation(TODAY, TODAY, false, kind))
        assertEquals(0, overdueOnMonthlyCreation(LocalDate(2026, 9, 1), TODAY, true, kind))
        assertEquals(0, overdueOnMonthlyCreation(LocalDate(2024, 3, 10), TODAY, false, SeriesKind.INSTALLMENT))
    }

    @Test
    fun `GIVEN a yearly start WHEN asking the next date THEN it is the first after today other than the start`() {
        assertEquals(LocalDate(2027, 6, 15), nextYearlyDate(TODAY, TODAY))
        assertEquals(LocalDate(2027, 3, 10), nextYearlyDate(LocalDate(2024, 3, 10), TODAY))
        assertEquals(LocalDate(2026, 9, 1), nextYearlyDate(LocalDate(2024, 9, 1), TODAY))
        assertEquals(LocalDate(2027, 9, 5), nextYearlyDate(LocalDate(2026, 9, 5), TODAY))
        assertEquals(LocalDate(2027, 2, 28), nextYearlyDate(LocalDate(2024, 2, 29), TODAY))
        assertEquals(LocalDate(2028, 2, 29), nextYearlyDate(LocalDate(2024, 2, 29), LocalDate(2027, 6, 15)))
    }
}
