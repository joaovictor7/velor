package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

class SeriesChangeUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(account("a"), account("b"), account("old", archived = true)),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW),
            Category("rent", "Rent", "RE", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW),
            Category("pay", "Pay", "PA", CategoryFlow.INCOME, createdAt = NOW, updatedAt = NOW),
        ),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val ids = FakeIdGenerator()
    private val create = CreateSeriesUseCase(
        seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )
    private val edit = EditSeriesOccurrenceUseCase(
        seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
    )
    private val delete = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)
    private val stop = StopSeriesRepeatingUseCase(seriesRepository, transactions, accounts, clock)
    private val undo = UndoSeriesChangeUseCase(seriesRepository, clock)
    private val complete = CompleteMonthlyOccurrencesUseCase(seriesRepository, clock, ids)
    private val change = OccurrenceEdit(
        description = "Rent",
        categoryId = "rent",
        accountId = "b",
        excludedFromTotals = false,
        amountCents = -9_000L,
        dayOfMonth = 20,
    )

    private suspend fun createMonthly() {
        create(
            SeriesDraft(
                id = "m1", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 5_000L,
                date = LocalDate(2026, 6, 5), firstSettled = true, accountId = "a", categoryId = "food",
                description = "Gym",
            ),
        )
    }

    private suspend fun snapshot() = seriesRepository.stored to transactions.getBySeries("m1").sortedBy { it.id }

    private fun <T> FinanceResult<T>.value() = (this as FinanceResult.Success).value

    @Test
    fun `GIVEN a monthly series WHEN editing this and the next and undoing THEN everything is exactly as before`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = edit("m1@2026-07", SeriesScope.THIS_AND_NEXT, change).value()

            val edited = transactions.getBySeries("m1")
                .filter { it.occurrenceMonth!! >= YearMonth(2026, 7) }
            assertTrue(edited.all { it.description == "Rent" && it.amountCents == -9_000L && it.date.day == 20 })
            assertEquals("Rent", seriesRepository.stored.single().description)
            assertEquals(20, seriesRepository.stored.single().dayOfMonth)
            assertEquals(before.second.first().amountCents, transactions.get("m1@2026-06")?.amountCents)

            undo(saved)

            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN an edit of only one WHEN undoing THEN that one returns and the series is untouched`() = runTest {
        createMonthly()
        val before = snapshot()

        val saved = edit("m1@2026-08", SeriesScope.THIS_ONLY, change).value()

        assertEquals(-9_000L, transactions.get("m1@2026-08")?.amountCents)
        assertEquals(before.first, seriesRepository.stored)
        undo(saved)
        assertEquals(before, snapshot())
    }

    @Test
    fun `GIVEN the paid first occurrence WHEN editing only it THEN it changes and undo is exact`() = runTest {
        createMonthly()
        val before = snapshot()

        val saved = edit("m1@2026-06", SeriesScope.THIS_ONLY, change.copy(dayOfMonth = null)).value()

        val paid = transactions.get("m1@2026-06")!!
        assertEquals(-9_000L, paid.amountCents)
        assertTrue(paid.settled)
        undo(saved)
        assertEquals(before, snapshot())
    }

    @Test
    fun `GIVEN the paid first occurrence WHEN editing only description and category and undoing THEN it is exact`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = edit(
                "m1@2026-06", SeriesScope.THIS_ONLY, OccurrenceEdit(description = "Fixed", categoryId = "rent"),
            ).value()

            val paid = transactions.get("m1@2026-06")!!
            val original = before.second.first { it.id == "m1@2026-06" }
            assertEquals(original.copy(description = "Fixed", categoryId = "rent", updatedAt = NOW), paid)
            assertTrue(paid.settled)
            assertEquals(before.first, seriesRepository.stored)
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN paid and pending occurrences WHEN editing a mixed change this and the next and undoing THEN it is exact`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = edit(
                "m1@2026-06", SeriesScope.THIS_AND_NEXT,
                OccurrenceEdit(description = "Fixed", amountCents = -9_000L),
            ).value()

            val paid = transactions.get("m1@2026-06")!!
            assertEquals("Fixed", paid.description)
            assertEquals(before.second.first().amountCents, paid.amountCents)
            assertTrue(paid.settled)
            assertEquals(-9_000L, transactions.get("m1@2026-07")?.amountCents)
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN paid and pending occurrences WHEN editing all of them and undoing THEN rows and series return`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = edit("m1@2026-07", SeriesScope.WHOLE_SERIES, change).value()

            assertEquals("Rent", transactions.get("m1@2026-06")?.description)
            assertEquals("Rent", seriesRepository.stored.single().description)
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN a series with a paid occurrence WHEN deleting the whole series THEN nothing is recreated and undo is exact`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = delete("m1@2026-08", SeriesScope.WHOLE_SERIES).value()

            assertTrue(seriesRepository.stored.isEmpty())
            assertTrue(transactions.getBySeries("m1").isEmpty())
            clock.today = LocalDate(2027, 3, 1)
            complete()
            assertTrue(transactions.getBySeries("m1").isEmpty())
            undo(saved)
            assertEquals(before, snapshot())
            assertTrue(transactions.get("m1@2026-06")!!.settled)
        }

    @Test
    fun `GIVEN a paid target WHEN deleting the whole series THEN it is allowed`() = runTest {
        createMonthly()

        val result = delete("m1@2026-06", SeriesScope.WHOLE_SERIES)

        assertIs<FinanceResult.Success<*>>(result)
        assertTrue(transactions.getBySeries("m1").isEmpty())
    }

    @Test
    fun `GIVEN an archived account or a category of the other flow WHEN editing THEN it fails`() = runTest {
        createMonthly()

        val archived = edit("m1@2026-07", SeriesScope.THIS_ONLY, change.copy(accountId = "old"))
        val wrongFlow = edit("m1@2026-07", SeriesScope.THIS_ONLY, change.copy(categoryId = "pay"))

        assertEquals(FinanceError.AccountNotFound, (archived as FinanceResult.Failure).error)
        assertEquals(FinanceError.CategoryNotFound, (wrongFlow as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN a simple transaction WHEN editing as a series THEN it is not editable`() = runTest {
        transactions.upsert(app.velor.core.domain.finance.transaction("simple"))

        val result = edit("simple", SeriesScope.THIS_ONLY, change)

        assertEquals(FinanceError.NotEditableTransaction, (result as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN a monthly series WHEN deleting this and the next and undoing THEN the end date and rows return`() =
        runTest {
            createMonthly()
            val before = snapshot()

            val saved = delete("m1@2026-09", SeriesScope.THIS_AND_NEXT).value()

            assertEquals(LocalDate(2026, 8, 31), seriesRepository.stored.single().endDate)
            assertNull(transactions.get("m1@2026-09"))
            assertNotNull(transactions.get("m1@2026-08"))
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN a deleted occurrence WHEN completing THEN it is not recreated`() = runTest {
        createMonthly()
        delete("m1@2026-08", SeriesScope.THIS_ONLY).value()

        clock.today = LocalDate(2026, 7, 1)
        complete()

        assertNull(transactions.get("m1@2026-08"))
    }

    @Test
    fun `GIVEN every occurrence pending WHEN deleting this and the next from the first THEN the series goes and undo brings it back`() =
        runTest {
            create(
                SeriesDraft(
                    id = "m1", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE,
                    amountMagnitudeCents = 5_000L, date = LocalDate(2026, 6, 5), firstSettled = false,
                    accountId = "a", categoryId = "food",
                ),
            )
            val before = snapshot()

            val saved = delete("m1@2026-06", SeriesScope.THIS_AND_NEXT).value()

            assertTrue(seriesRepository.stored.isEmpty())
            assertTrue(transactions.getBySeries("m1").isEmpty())
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN a monthly series WHEN stopping and undoing THEN the next ones and the open end return`() = runTest {
        createMonthly()
        val before = snapshot()

        val saved = stop("m1@2026-07").value()

        assertEquals(LocalDate(2026, 7, 31), seriesRepository.stored.single().endDate)
        assertNotNull(transactions.get("m1@2026-07"))
        assertNull(transactions.get("m1@2026-08"))
        undo(saved)
        assertEquals(before, snapshot())
        assertNull(seriesRepository.stored.single().endDate)
    }

    @Test
    fun `GIVEN an edit this and the next WHEN the completer creates later months THEN they use the new values`() =
        runTest {
            createMonthly()
            edit("m1@2026-07", SeriesScope.THIS_AND_NEXT, change).value()

            clock.today = LocalDate(2026, 8, 1)
            complete()

            val later = transactions.get("m1@2027-07")
            assertNotNull(later)
            assertEquals("Rent", later.description)
            assertEquals(-9_000L, later.amountCents)
            assertEquals("b", later.accountId)
            assertEquals(20, later.date.day)
        }

    @Test
    fun `GIVEN a later this and the next WHEN an earlier only this was edited THEN the later edit overwrites it`() =
        runTest {
            createMonthly()
            edit("m1@2026-09", SeriesScope.THIS_ONLY, change.copy(description = "Special")).value()

            edit("m1@2026-08", SeriesScope.THIS_AND_NEXT, change.copy(description = "General")).value()

            assertEquals("General", transactions.get("m1@2026-09")?.description)
        }

    @Test
    fun `GIVEN an edit WHEN undoing later THEN the restored rows carry the time of the undo`() = runTest {
        createMonthly()
        val saved = edit("m1@2026-07", SeriesScope.THIS_AND_NEXT, change).value()
        val later = NOW + 1.hours
        clock.now = later

        undo(saved)

        assertEquals(later, seriesRepository.stored.single().updatedAt)
        assertTrue(transactions.getBySeries("m1").filter { it.id >= "m1@2026-07" }.all { it.updatedAt == later })
    }

    @Test
    fun `GIVEN a series whose category was deleted WHEN editing only the description THEN the category stays`() =
        runTest {
            createMonthly()
            seriesRepository.apply(SeriesWrite(seriesRepository.get("m1")!!.copy(categoryId = "gone"), at = NOW))

            edit("m1@2026-07", SeriesScope.THIS_AND_NEXT, OccurrenceEdit(description = "Renamed")).value()

            assertEquals("gone", seriesRepository.stored.single().categoryId)
            assertEquals("Renamed", seriesRepository.stored.single().description)
            assertEquals("food", transactions.get("m1@2026-07")?.categoryId)
        }

    @Test
    fun `GIVEN installments WHEN stopping THEN it fails with an invalid link`() = runTest {
        create(
            SeriesDraft(
                id = "i1", kind = SeriesKind.INSTALLMENT, type = TransactionType.EXPENSE,
                amountMagnitudeCents = 10_000L, installments = 3, date = TODAY, firstSettled = false,
                accountId = "a", categoryId = "food",
            ),
        )
        val target = transactions.getBySeries("i1").first().id

        val result = stop(target)

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.InvalidSeriesLink, result.error)
    }

    @Test
    fun `GIVEN an edit that changes nothing WHEN saved THEN no row or series is touched`() = runTest {
        createMonthly()
        val target = transactions.getBySeries("m1").first().id
        val before = snapshot()

        edit(target, SeriesScope.THIS_AND_NEXT, OccurrenceEdit())

        assertEquals(before, snapshot())
    }

    @Test
    fun `GIVEN a series with an impossible day WHEN completing THEN the valid series are still completed`() =
        runTest {
            val bad = TransactionSeries(
                id = "bad", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "food", amountCents = -1_000L,
                description = "Bad", startDate = TODAY, createdAt = NOW, updatedAt = NOW, dayOfMonth = 0,
            )
            val repository = FakeTransactionSeriesRepository(initial = listOf(bad), transactions = transactions)
            CreateSeriesUseCase(repository, accounts, categories, clock, ids, tags = FakeTagRepository())(
                SeriesDraft(
                    id = "m1", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 5_000L,
                    date = LocalDate(2026, 6, 5), firstSettled = true, accountId = "a", categoryId = "food",
                    description = "Gym",
                ),
            )
            val before = transactions.getBySeries("m1").size
            clock.today = TODAY.plus(3, DateTimeUnit.MONTH)

            CompleteMonthlyOccurrencesUseCase(repository, clock, ids)()

            assertTrue(transactions.getBySeries("m1").size > before)
        }

    @Test
    fun `GIVEN a series change running WHEN the completion starts THEN it waits for the change to finish`() = runTest {
        val gate = CompletableDeferred<Unit>()
        var completed = false
        launch(start = CoroutineStart.UNDISPATCHED) { seriesRepository.exclusively { gate.await() } }
        launch(start = CoroutineStart.UNDISPATCHED) {
            complete()
            completed = true
        }
        runCurrent()
        assertFalse(completed)

        gate.complete(Unit)
        runCurrent()

        assertTrue(completed)
    }


    @Test
    fun `GIVEN a yearly series WHEN stopping it and undoing THEN both next ones go and come back`() = runTest {
        create(
            SeriesDraft(
                id = "y1",
                kind = SeriesKind.YEARLY,
                type = TransactionType.EXPENSE,
                amountMagnitudeCents = 5_000L,
                date = TODAY,
                firstSettled = false,
                accountId = "a",
                categoryId = "rent",
            ),
        )
        val rows = transactions.getBySeries("y1").sortedBy { it.date }
        assertEquals(3, rows.size)
        val before = seriesRepository.stored to rows

        val saved = stop(rows.first().id).value()

        assertEquals(listOf(rows.first().id), transactions.getBySeries("y1").map { it.id })
        complete()
        assertEquals(1, transactions.getBySeries("y1").size)
        undo(saved)
        assertEquals(before, seriesRepository.stored to transactions.getBySeries("y1").sortedBy { it.date })
    }
}
