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
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.series
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeriesUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            account("a"),
            account("card", settleInstallmentsFrom = LocalDate(2026, 6, 1)),
            account("wide", settleInstallmentsFrom = LocalDate(2023, 1, 1)),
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
    private val create = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids)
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

    private fun installmentDates() = transactions.stored.sortedBy { it.installmentNumber }.map { it.date }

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
        assertEquals(TODAY, stored.first().settledOn)
        assertTrue(stored.drop(1).all { it.settledOn == null })
    }

    @Test
    fun `GIVEN a settling account WHEN the first installment falls on the statement THEN it gets no payment date`() =
        runTest {
            create(installments(firstSettled = true, accountId = "card"))

            assertNull(transactions.stored.single { it.installmentNumber == 1 }.settledOn)
        }

    @Test
    fun `GIVEN a settling account WHEN bought after the closing THEN every installment moves one month on and stays on the statement`() =
        runTest {
            val result = create(installments(accountId = "card", firstSettled = true, afterClosing = true))

            assertIs<FinanceResult.Success<SavedSeries>>(result)
            val stored = transactions.stored.sortedBy { it.installmentNumber }
            assertEquals(listOf(LocalDate(2026, 7, 15), LocalDate(2026, 8, 15), LocalDate(2026, 9, 15)), stored.map { it.date })
            assertTrue(stored.all { it.autoSettle && it.settledOn == null })
            val series = seriesRepository.stored.single()
            assertEquals(LocalDate(2026, 7, 15), series.startDate)
            assertEquals(15, series.dayOfMonth)
        }

    @Test
    fun `GIVEN a settling account WHEN not bought after the closing THEN the installments start on the purchase date`() =
        runTest {
            create(installments(accountId = "card", afterClosing = false))

            assertEquals(listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15), LocalDate(2026, 8, 15)), installmentDates())
            assertEquals(LocalDate(2026, 6, 15), seriesRepository.stored.single().startDate)
        }

    @Test
    fun `GIVEN a purchase on day thirty one WHEN bought after the closing THEN the day is kept and short months use their last day`() =
        runTest {
            create(installments(count = 4, date = LocalDate(2026, 1, 31), accountId = "wide", afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 2, 28), LocalDate(2026, 3, 31), LocalDate(2026, 4, 30), LocalDate(2026, 5, 31)),
                installmentDates(),
            )
            assertEquals(31, seriesRepository.stored.single().dayOfMonth)
        }

    @Test
    fun `GIVEN a purchase on day twenty nine WHEN bought after the closing THEN march keeps the day`() = runTest {
        create(installments(count = 2, date = LocalDate(2026, 1, 29), accountId = "wide", afterClosing = true))

        assertEquals(listOf(LocalDate(2026, 2, 28), LocalDate(2026, 3, 29)), installmentDates())
    }

    @Test
    fun `GIVEN a purchase on day thirty WHEN bought after the closing THEN march keeps the day`() = runTest {
        create(installments(count = 2, date = LocalDate(2026, 1, 30), accountId = "wide", afterClosing = true))

        assertEquals(listOf(LocalDate(2026, 2, 28), LocalDate(2026, 3, 30)), installmentDates())
    }

    @Test
    fun `GIVEN a leap year WHEN bought on day thirty one after the closing THEN february has the twenty ninth`() =
        runTest {
            create(installments(count = 2, date = LocalDate(2024, 1, 31), accountId = "wide", afterClosing = true))

            assertEquals(listOf(LocalDate(2024, 2, 29), LocalDate(2024, 3, 31)), installmentDates())
        }

    @Test
    fun `GIVEN a purchase in december WHEN bought after the closing THEN the first installment is in january`() =
        runTest {
            create(installments(count = 3, date = LocalDate(2025, 12, 31), accountId = "wide", afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 1, 31), LocalDate(2026, 2, 28), LocalDate(2026, 3, 31)),
                installmentDates(),
            )
        }

    @Test
    fun `GIVEN an account that does not settle installments WHEN bought after the closing THEN nothing moves`() =
        runTest {
            create(installments(accountId = "a", afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 6, 15), LocalDate(2026, 7, 15), LocalDate(2026, 8, 15)),
                installmentDates(),
            )
        }

    @Test
    fun `GIVEN a future month WHEN bought after the closing THEN the first installment goes a month on`() =
        runTest {
            create(installments(accountId = "card", date = LocalDate(2026, 7, 10), afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10), LocalDate(2026, 10, 10)),
                installmentDates(),
            )
        }

    @Test
    fun `GIVEN the month before the account settles WHEN bought after the closing THEN it lands on the first statement`() =
        runTest {
            create(installments(accountId = "card", date = LocalDate(2026, 5, 10), afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 6, 10), LocalDate(2026, 7, 10), LocalDate(2026, 8, 10)),
                installmentDates(),
            )
        }

    @Test
    fun `GIVEN two months before the account settles WHEN bought after the closing THEN nothing moves`() =
        runTest {
            create(installments(accountId = "card", date = LocalDate(2026, 4, 10), afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 4, 10), LocalDate(2026, 5, 10), LocalDate(2026, 6, 10)),
                installmentDates(),
            )
        }

    @Test
    fun `GIVEN installments moved after the closing WHEN undoing THEN everything is removed`() = runTest {
        val saved = (create(installments(accountId = "card", afterClosing = true)) as FinanceResult.Success).value

        undo(saved)

        assertTrue(transactions.stored.isEmpty())
        assertTrue(seriesRepository.stored.isEmpty())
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
        assertEquals(LocalDate(2026, 6, 5), stored.first().settledOn)
        assertTrue(stored.drop(1).all { it.settledOn == null })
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
}
