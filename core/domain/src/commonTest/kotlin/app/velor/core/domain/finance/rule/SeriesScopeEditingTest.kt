package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

class SeriesScopeEditingTest : BaseTest() {

    private val accounts = listOf(account("a"), account("b"), account("card", settleInstallmentsFrom = TODAY, statementClosingDay = 10))

    private fun installment(number: Int, settled: Boolean = false, accountId: String = "a") = transaction(
        "i$number", amountCents = -1_000L, date = LocalDate(2026, 3 + number, 10), settled = settled,
        accountId = accountId, seriesId = "s", installmentNumber = number,
    )

    private fun purchase(rows: List<FinancialTransaction>) = series(
        kind = SeriesKind.INSTALLMENT, amountCents = rows.sumOf { it.amountCents }, installments = rows.size,
        startDate = rows.first().date,
    )

    private val paidPurchase = (1..3).map { installment(it, settled = true) }

    private val mixed = listOf(installment(1), installment(2, settled = true), installment(3), installment(4))

    private fun recurring(
        kind: SeriesKind,
        endDate: LocalDate? = null,
    ): Pair<TransactionSeries, List<FinancialTransaction>> {
        val months = listOf(YearMonth(2026, 5), YearMonth(2026, 6))
        val rows = months.map {
            transaction(
                "s@$it", date = LocalDate(it.year, it.month, 10), settled = true, seriesId = "s",
                occurrenceMonth = it,
            )
        }
        val plan = series(kind = kind, amountCents = -1_000L, startDate = rows.first().date, endDate = endDate)
        return plan to rows
    }

    private fun plan(
        stored: TransactionSeries,
        rows: List<FinancialTransaction>,
        targetId: String,
        scope: SeriesScope,
        edit: OccurrenceEdit,
    ) = planOccurrenceEdit(stored, rows, targetId, scope, edit, accounts, TODAY, NOW)

    @Test
    fun `GIVEN a purchase all paid WHEN editing only the description of all THEN rows and series take it`() {
        val write = plan(
            purchase(paidPurchase), paidPurchase, "i2", SeriesScope.WHOLE_SERIES, OccurrenceEdit(description = "New"),
        ).getOrNull()

        assertEquals(paidPurchase.map { it.copy(description = "New", updatedAt = NOW) }, write?.upserts)
        assertEquals(purchase(paidPurchase).copy(description = "New", updatedAt = NOW), write?.series)
    }

    @Test
    fun `GIVEN a purchase all paid WHEN editing only the amount THEN fails as settled`() {
        val result = plan(
            purchase(paidPurchase), paidPurchase, "i2", SeriesScope.WHOLE_SERIES, OccurrenceEdit(amountCents = -5L),
        )

        assertEquals(FinanceError.OccurrenceSettled, result.errorOrNull())
    }

    @Test
    fun `GIVEN an open recurrence all paid WHEN editing value account and day THEN only the series changes`() {
        listOf(SeriesKind.MONTHLY, SeriesKind.YEARLY).forEach { kind ->
            val (stored, rows) = recurring(kind)
            listOf(SeriesScope.THIS_AND_NEXT, SeriesScope.WHOLE_SERIES).forEach { scope ->
                val write = plan(
                    stored, rows, rows.first().id, scope,
                    OccurrenceEdit(amountCents = -2_000L, accountId = "b", dayOfMonth = 20),
                ).getOrNull()

                assertEquals(emptyList(), write?.upserts, "$kind $scope")
                assertEquals(
                    stored.copy(amountCents = -2_000L, accountId = "b", dayOfMonth = 20, updatedAt = NOW),
                    write?.series,
                    "$kind $scope",
                )
            }
        }
    }

    @Test
    fun `GIVEN an ended recurrence all paid WHEN editing value account and day THEN fails as settled`() {
        listOf(SeriesKind.MONTHLY, SeriesKind.YEARLY).forEach { kind ->
            val (stored, rows) = recurring(kind, endDate = LocalDate(2026, 6, 30))

            val result = plan(
                stored, rows, rows.first().id, SeriesScope.WHOLE_SERIES,
                OccurrenceEdit(amountCents = -2_000L, accountId = "b", dayOfMonth = 20),
            )

            assertEquals(FinanceError.OccurrenceSettled, result.errorOrNull(), "$kind")
        }
    }

    @Test
    fun `GIVEN installments WHEN editing this and the previous THEN paid keep and totals follow`() {
        val stored = purchase(mixed)

        val write = plan(
            stored, mixed, "i3", SeriesScope.THIS_AND_PREVIOUS,
            OccurrenceEdit(description = "New", amountCents = -3_000L, accountId = "b", dayOfMonth = 20),
        ).getOrNull()

        assertNotNull(write)
        val changed = listOf(1, 3).map {
            mixed[it - 1].copy(
                description = "New", amountCents = -3_000L, accountId = "b",
                date = LocalDate(2026, 3 + it, 20), updatedAt = NOW,
            )
        }
        assertEquals(listOf(changed[0], mixed[1].copy(description = "New", updatedAt = NOW), changed[1]), write.upserts)
        assertEquals(
            stored.copy(amountCents = -8_000L, startDate = LocalDate(2026, 4, 20), updatedAt = NOW),
            write.series,
        )
    }

    @Test
    fun `GIVEN a recurrence WHEN editing this and the previous THEN the series and the later ones stay`() {
        val (stored, paid) = recurring(SeriesKind.MONTHLY)
        val later = transaction(
            "s@2026-07", date = LocalDate(2026, 7, 10), seriesId = "s", occurrenceMonth = YearMonth(2026, 7),
        )

        val write = plan(
            stored, paid + later, "s@2026-06", SeriesScope.THIS_AND_PREVIOUS, OccurrenceEdit(description = "New"),
        ).getOrNull()

        assertEquals(paid.map { it.id }, write?.upserts?.map { it.id })
        assertEquals(null, write?.series)
    }

    @Test
    fun `GIVEN installments WHEN deleting this and the previous THEN it is refused`() {
        val result = planOccurrenceDeletion(
            purchase(mixed), mixed, "i3", SeriesScope.THIS_AND_PREVIOUS, accounts, TODAY, NOW,
        )

        assertEquals(FinanceError.ScopeNotAllowed, result.errorOrNull())
    }

    @Test
    fun `GIVEN paid by hand and by statement WHEN editing the amount of all THEN only pending rows are written`() {
        val rows = listOf(
            installment(1, settled = true),
            installment(3, accountId = "card"),
            installment(4, accountId = "card"),
        )
        val before = Ledger(accounts, rows, TODAY)

        val write = plan(
            purchase(rows), rows, "i4", SeriesScope.WHOLE_SERIES, OccurrenceEdit(amountCents = -2_000L),
        ).getOrNull()

        assertNotNull(write)
        assertEquals(listOf(rows[2].copy(amountCents = -2_000L, updatedAt = NOW)), write.upserts)
        assertEquals(before.status(rows[2]), before.status(write.upserts.single()))
    }

    @Test
    fun `GIVEN a row that already has the description WHEN editing all THEN it is not written`() {
        val rows = listOf(installment(1).copy(description = "New"), installment(2, settled = true), installment(3))

        val write = plan(
            purchase(rows), rows, "i1", SeriesScope.WHOLE_SERIES, OccurrenceEdit(description = "New"),
        ).getOrNull()

        assertEquals(
            listOf(rows[1], rows[2]).map { it.copy(description = "New", updatedAt = NOW) },
            write?.upserts,
        )
    }

    private fun reachOf(
        stored: TransactionSeries,
        rows: List<FinancialTransaction>,
        targetId: String,
    ) = seriesScopeReaches(stored, rows, targetId, accounts, TODAY)!!

    @Test
    fun `GIVEN installments WHEN listing the reach of the first middle and last THEN the availability follows`() {
        val expected = mapOf(
            "i1" to listOf(true, false, true, true),
            "i2" to listOf(true, true, true, true),
            "i4" to listOf(true, true, false, true),
        )

        expected.forEach { (target, available) ->
            val reaches = reachOf(purchase(mixed), mixed, target)

            assertEquals(SeriesScope.entries.toList(), reaches.map { it.scope })
            assertEquals(available, reaches.map { it.available }, target)
            assertEquals(List(4) { false }, reaches.map { it.followsFuture }, target)
        }
    }

    @Test
    fun `GIVEN paid by hand and by statement WHEN listing the reach THEN only pending ones can change value`() {
        val rows = listOf(installment(1, settled = true), installment(3, accountId = "card"), installment(4))

        val whole = reachOf(purchase(rows), rows, "i3").last()

        assertEquals(listOf("i1", "i3", "i4"), whole.reached.map { it.id })
        assertEquals(listOf("i4"), whole.valueChangeable.map { it.id })
        assertEquals(rows[1].date.yearMonth, TODAY.yearMonth)
    }

    @Test
    fun `GIVEN an open recurrence WHEN listing the reach of the last THEN only next and all follow the future`() {
        val (stored, rows) = recurring(SeriesKind.MONTHLY)

        val reaches = reachOf(stored, rows, rows.last().id)

        assertEquals(listOf(false, false, true, true), reaches.map { it.followsFuture })
        assertEquals(listOf(true, true, true, true), reaches.map { it.available })
    }
}
