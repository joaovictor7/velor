package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.series
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SeriesUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            account("a"),
            account("card", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10),
            account("wide", settleInstallmentsFrom = LocalDate(2023, 1, 1), statementClosingDay = 10),
            account("old", archived = true),
        ),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW),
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
    private val undo = UndoCreateSeriesUseCase(seriesRepository, transactions, clock)
    private val complete = CompleteMonthlyOccurrencesUseCase(seriesRepository, clock, ids)

    private fun installments(
        total: Long = 10_000L,
        count: Int? = 3,
        date: LocalDate = TODAY,
        firstSettled: Boolean = false,
        accountId: String = "a",
        afterClosing: Boolean = false,
    ) = SeriesDraft(
        id = "s1",
        kind = SeriesKind.INSTALLMENT,
        type = TransactionType.EXPENSE,
        amountMagnitudeCents = total,
        installments = count,
        date = date,
        firstSettled = firstSettled,
        afterStatementClosing = afterClosing,
        accountId = accountId,
        categoryId = "food",
    )

    private fun monthly(
        type: TransactionType = TransactionType.EXPENSE,
        date: LocalDate = LocalDate(2026, 6, 5),
        firstSettled: Boolean = false,
    ) = SeriesDraft(
        id = "m1",
        kind = SeriesKind.MONTHLY,
        type = type,
        amountMagnitudeCents = 5_000L,
        date = date,
        firstSettled = firstSettled,
        accountId = "a",
        categoryId = if (type == TransactionType.INCOME) "pay" else "food",
    )

    @Test
    fun `GIVEN a total of one hundred in three WHEN creating THEN the parts add up exactly and carry the cents first`() =
        runTest {
            val result = create(installments())

            assertIs<FinanceResult.Success<SavedSeries>>(result)
            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertEquals(listOf(-3_334L, -3_333L, -3_333L), stored.map { it.amountCents })
            assertEquals(-10_000L, stored.sumOf { it.amountCents })
            assertEquals(listOf(1, 2, 3), stored.map { it.installmentNumber })
            assertEquals(listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15), LocalDate(2026, 8, 15)), stored.map { it.date })
            assertEquals(-10_000L, seriesRepository.stored.single().amountCents)
        }

    @Test
    fun `GIVEN the first installment on day thirty one WHEN creating THEN short months use their last day`() = runTest {
        create(installments(count = 3, date = LocalDate(2026, 1, 31)))

        val dates = transactions.stored.sortedBy { it.installmentNumber }.map { it.date }
        assertEquals(listOf(LocalDate(2026, 1, 31), LocalDate(2026, 2, 28), LocalDate(2026, 3, 31)), dates)
    }

    @Test
    fun `GIVEN the first installment is paid WHEN creating THEN only the first one has a payment date`() = runTest {
        create(installments(firstSettled = true))

        val stored = transactions.stored.sortedBy { it.installmentNumber }
        assertEquals(TODAY, stored.first().date)
        assertTrue(stored.first().settled)
        assertTrue(stored.drop(1).all { !it.settled })
    }

    @Test
    fun `GIVEN a settling account WHEN the first installment falls on the statement THEN it gets no payment date`() =
        runTest {
            create(installments(firstSettled = true, accountId = "card"))

            assertFalse(transactions.stored.single { it.installmentNumber == 1 }.settled)
        }

    @Test
    fun `GIVEN counts of one and one hundred WHEN creating THEN nothing is written`() = runTest {
        listOf(1, 100, null).forEach { count ->
            val result = create(installments(count = count))

            assertEquals(FinanceError.InvalidInstallmentCount, (result as FinanceResult.Failure).error)
        }
        assertTrue(transactions.stored.isEmpty())
        assertTrue(seriesRepository.stored.isEmpty())
    }

    @Test
    fun `GIVEN a total smaller than the count in cents WHEN creating THEN it fails`() = runTest {
        val result = create(installments(total = 2L, count = 3))

        assertEquals(FinanceError.AmountTooSmallForInstallments, (result as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN income or a transfer WHEN creating installments THEN it fails`() = runTest {
        val income = create(installments().copy(type = TransactionType.INCOME, categoryId = "pay"))
        val transfer = create(monthly(type = TransactionType.TRANSFER))

        assertEquals(FinanceError.InstallmentMustBeExpense, (income as FinanceResult.Failure).error)
        assertEquals(FinanceError.InvalidSeriesLink, (transfer as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN an archived account or a category of the other flow WHEN creating THEN it fails`() = runTest {
        val archived = create(installments(accountId = "old"))
        val wrongFlow = create(installments().copy(categoryId = "pay"))

        assertEquals(FinanceError.AccountNotFound, (archived as FinanceResult.Failure).error)
        assertEquals(FinanceError.CategoryNotFound, (wrongFlow as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN a monthly income WHEN creating THEN it covers twelve months and only the first can be paid`() = runTest {
        create(monthly(type = TransactionType.INCOME, firstSettled = true))

        val stored = transactions.stored.sortedBy { it.date }
        assertEquals(12, stored.size)
        assertEquals(LocalDate(2026, 6, 5), stored.first().date)
        assertTrue(stored.first().settled)
        assertTrue(stored.drop(1).all { !it.settled })
        assertTrue(stored.all { it.amountCents == 5_000L })
    }

    @Test
    fun `GIVEN a monthly entry on day thirty one WHEN creating THEN short months use their last day`() = runTest {
        create(monthly(date = LocalDate(2026, 1, 31)))

        val dates = transactions.stored.map { it.date }
        assertTrue(LocalDate(2026, 2, 28) in dates)
        assertTrue(LocalDate(2026, 3, 31) in dates)
    }

    @Test
    fun `GIVEN a paid first entry dated in the future WHEN creating THEN it fails`() = runTest {
        val result = create(monthly(date = LocalDate(2026, 7, 1), firstSettled = true))

        assertEquals(FinanceError.FutureSettlement, (result as FinanceResult.Failure).error)
        assertTrue(transactions.stored.isEmpty())
    }

    private suspend fun assertFirstPaidAhead(date: LocalDate, accountId: String) {
        val result = create(installments(date = date, firstSettled = true, accountId = accountId))

        assertIs<FinanceResult.Success<SavedSeries>>(result)
        val stored = transactions.stored.sortedBy { it.installmentNumber }
        assertTrue(stored.first().settled)
        assertEquals(date, stored.first().date)
        assertTrue(stored.drop(1).all { !it.settled })
    }

    @Test
    fun `GIVEN a paid first installment dated tomorrow WHEN creating THEN it is paid on its own date`() =
        runTest { assertFirstPaidAhead(LocalDate(2026, 6, 16), "a") }

    @Test
    fun `GIVEN a paid first installment dated next month WHEN creating THEN it is paid on its own date`() =
        runTest { assertFirstPaidAhead(LocalDate(2026, 7, 15), "card") }

    @Test
    fun `GIVEN a paid first installment marked for the next statement WHEN creating THEN it is paid on its own date and keeps the mark`() =
        runTest {
            val purchase = installments(
                date = LocalDate(2026, 6, 16), firstSettled = true, accountId = "card", afterClosing = true,
            )
            val result = create(purchase)

            assertIs<FinanceResult.Success<SavedSeries>>(result)
            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertTrue(stored.all { it.onNextStatement })
            assertEquals(LocalDate(2026, 6, 16), stored.first().date)
            assertTrue(stored.first().settled)
            assertTrue(stored.drop(1).all { !it.settled })
        }

    @Test
    fun `GIVEN a first installment marked for the next statement and not paid WHEN creating THEN nothing is paid`() =
        runTest {
            create(installments(accountId = "card", afterClosing = true))

            assertTrue(transactions.stored.all { it.onNextStatement && !it.settled })
        }

    @Test
    fun `GIVEN a paid first monthly entry dated tomorrow WHEN creating THEN it still fails`() = runTest {
        val result = create(monthly(date = LocalDate(2026, 6, 16), firstSettled = true))

        assertEquals(FinanceError.FutureSettlement, (result as FinanceResult.Failure).error)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a failing repository WHEN creating THEN the error comes out and nothing is kept`() = runTest {
        seriesRepository.failure = IllegalStateException("write")

        assertFailsWith<IllegalStateException> { create(installments()) }

        assertTrue(transactions.stored.isEmpty())
        assertTrue(seriesRepository.stored.isEmpty())
    }

    @Test
    fun `GIVEN a created series WHEN undoing THEN the series and everything it created are gone`() = runTest {
        val saved = (create(monthly()) as FinanceResult.Success).value
        clock.today = LocalDate(2026, 9, 1)
        complete()
        assertTrue(transactions.stored.size > 12)

        undo(saved)

        assertTrue(transactions.stored.isEmpty())
        assertTrue(seriesRepository.stored.isEmpty())
    }

    @Test
    fun `GIVEN a monthly series WHEN completing twice THEN the second run creates nothing`() = runTest {
        seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))

        complete()
        val first = transactions.stored.map { it.id }.toSet()
        complete()

        assertEquals(12, first.size)
        assertEquals(first, transactions.stored.map { it.id }.toSet())
    }

    @Test
    fun `GIVEN a deleted occurrence WHEN completing THEN it is not brought back`() = runTest {
        seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))
        complete()
        val removed = transactions.stored.sortedBy { it.date }[3]
        transactions.delete(removed.id, NOW)

        complete()

        assertEquals(11, transactions.stored.size)
        assertTrue(transactions.stored.none { it.id == removed.id })
    }

    @Test
    fun `GIVEN the month turns WHEN completing THEN only the new month is added`() = runTest {
        seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))
        complete()
        clock.today = LocalDate(2026, 7, 1)

        complete()

        assertEquals(13, transactions.stored.size)
    }

    @Test
    fun `GIVEN a series that ended while the app stayed closed WHEN completing THEN every occurrence up to the end exists`() =
        runTest {
            val ended = series("m", startDate = LocalDate(2026, 6, 5), endDate = LocalDate(2027, 12, 31))
            seriesRepository.apply(SeriesWrite(ended, at = NOW))
            clock.today = LocalDate(2028, 3, 10)

            complete()

            assertEquals(19, transactions.stored.size)
            val last = transactions.stored.maxOf { it.date }
            assertEquals(LocalDate(2027, 12, 5), last)
        }

    @Test
    fun `GIVEN a series stopped right before the completer writes WHEN completing THEN nothing past its end exists`() =
        runTest {
            seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))
            val stopping = object : TransactionSeriesRepository by seriesRepository {
                override suspend fun completeMonthly(
                    missingFor: (TransactionSeries, Set<YearMonth>) -> List<FinancialTransaction>,
                ) {
                    val stored = seriesRepository.get("m")!!
                    seriesRepository.apply(SeriesWrite(stored.copy(endDate = LocalDate(2026, 8, 31)), at = NOW))
                    seriesRepository.completeMonthly(missingFor)
                }
            }

            CompleteMonthlyOccurrencesUseCase(stopping, clock, ids)()

            assertEquals(3, transactions.stored.size)
            assertTrue(transactions.stored.all { it.date <= LocalDate(2026, 8, 31) })
        }

    @Test
    fun `GIVEN a series deleted right before the completer writes WHEN completing THEN nothing is created for it`() =
        runTest {
            seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))
            val deleting = object : TransactionSeriesRepository by seriesRepository {
                override suspend fun completeMonthly(
                    missingFor: (TransactionSeries, Set<YearMonth>) -> List<FinancialTransaction>,
                ) {
                    seriesRepository.apply(SeriesWrite(series("m"), deleteSeries = true, at = NOW))
                    seriesRepository.completeMonthly(missingFor)
                }
            }

            CompleteMonthlyOccurrencesUseCase(deleting, clock, ids)()

            assertTrue(transactions.stored.isEmpty())
        }

    @Test
    fun `GIVEN a series with an invalid description WHEN completing THEN the other series are still completed`() =
        runTest {
            val invalid = series("bad", startDate = LocalDate(2026, 6, 5), description = "x".repeat(121))
            seriesRepository.apply(SeriesWrite(invalid, at = NOW))
            seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))

            complete()

            assertTrue(transactions.stored.none { it.seriesId == "bad" })
            assertEquals(12, transactions.stored.count { it.seriesId == "m" })
        }

    @Test
    fun `GIVEN two runs at once WHEN completing THEN occurrences are created once`() = runTest {
        seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))

        listOf(async { complete() }, async { complete() }).awaitAll()

        assertEquals(12, transactions.stored.size)
    }

    @Test
    fun `GIVEN a future occurrence paid ahead WHEN completing again THEN none is duplicated or skipped`() = runTest {
        seriesRepository.apply(SeriesWrite(series("m", startDate = LocalDate(2026, 6, 5)), at = NOW))
        complete()
        val before = transactions.stored.map { it.id }.toSet()
        val future = transactions.stored.sortedBy { it.date }[2]
        SetTransactionSettledUseCase(transactions, accounts, seriesRepository, clock)(future.id, settled = true)

        complete()
        clock.today = LocalDate(2026, 7, 15)
        complete()

        val months = transactions.stored.map { it.occurrenceMonth }
        assertEquals(months.size, months.toSet().size)
        assertEquals(13, months.size)
        assertTrue(transactions.stored.map { it.id }.containsAll(before))
        assertEquals(TODAY, transactions.stored.single { it.id == future.id }.date)
        assertEquals(future.occurrenceMonth, transactions.stored.single { it.id == future.id }.occurrenceMonth)
    }

    @Test
    fun `GIVEN a paid first installment dated in the past WHEN creating THEN it is paid on its own date`() =
        runTest { assertFirstPaidAhead(LocalDate(2026, 6, 1), "a") }


    private fun yearly(date: LocalDate = LocalDate(2026, 6, 20)) =
        monthly(date = date).copy(id = "y1", kind = SeriesKind.YEARLY)

    private fun liveYears() = transactions.stored.map { it.occurrenceMonth!!.year }.sorted()

    private fun pendingAfterToday() =
        transactions.stored.filter { !it.settled && it.date > clock.today }.map { it.date }.sorted()

    @Test
    fun `GIVEN a yearly entry WHEN creating THEN the two next ones exist and completing adds nothing`() = runTest {
        assertIs<FinanceResult.Success<SavedSeries>>(create(yearly(date = TODAY)))

        assertEquals(listOf(2026, 2027, 2028), liveYears())
        complete()
        assertEquals(listOf(2026, 2027, 2028), liveYears())

        clock.today = LocalDate(2027, 6, 1)
        complete()
        assertEquals(listOf(2026, 2027, 2028, 2029), liveYears())
    }

    @Test
    fun `GIVEN a yearly series WHEN the next one is paid ahead and completed THEN a future one is still there`() =
        runTest {
            create(yearly())
            val next = transactions.stored.sortedBy { it.date }[1]

            SetTransactionSettledUseCase(transactions, accounts, seriesRepository, clock)(next.id, settled = true)
            SetTransactionSettledUseCase(transactions, accounts, seriesRepository, clock)(
                transactions.stored.minBy { it.occurrenceMonth!! }.id,
                settled = true,
            )
            complete()

            assertEquals(listOf(2026, 2027, 2028), liveYears())
            assertEquals(listOf(LocalDate(2028, 6, 20)), pendingAfterToday())
        }

    @Test
    fun `GIVEN a yearly series WHEN only the next one is deleted and completed THEN it stays deleted`() = runTest {
        create(yearly())
        val next = transactions.stored.sortedBy { it.date }[1]
        DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)(next.id, SeriesScope.THIS_ONLY)

        complete()

        assertEquals(listOf(2026, 2028), liveYears())
        assertTrue(LocalDate(2028, 6, 20) in pendingAfterToday())
    }

    @Test
    fun `GIVEN a monthly series WHEN completing THEN it reaches eleven months ahead`() = runTest {
        create(monthly())

        complete()

        assertEquals(YearMonth(2027, 5), transactions.stored.maxOf { it.occurrenceMonth!! })
        assertEquals(12, transactions.stored.size)
    }

    @Test
    fun `GIVEN a yearly series WHEN asking the reach THEN it follows the future only when the end allows`() = runTest {
        create(yearly())
        val rows = transactions.stored.sortedBy { it.date }
        val stored = seriesRepository.stored.single()
        suspend fun follows(endDate: LocalDate?) = seriesScopeReaches(
            stored.copy(endDate = endDate), rows, rows[1].id, accounts.observeAll().first(), TODAY,
        )!!.first { it.scope == SeriesScope.THIS_AND_NEXT }.followsFuture

        assertTrue(follows(null))
        assertFalse(follows(LocalDate(2028, 6, 20)))
        assertFalse(follows(LocalDate(2029, 6, 19)))
        assertTrue(follows(LocalDate(2029, 6, 20)))
    }
}
