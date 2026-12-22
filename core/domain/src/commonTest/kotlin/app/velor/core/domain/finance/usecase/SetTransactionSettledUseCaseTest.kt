package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertIs
import kotlin.test.assertNull

class SetTransactionSettledUseCaseTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = app.velor.core.domain.finance.NOW)
    private val accounts = FakeFinancialAccountRepository(listOf(account("a", settleInstallmentsFrom = LocalDate(2026, 6, 1))))
    private val useCase = SetTransactionSettledUseCase(transactions, accounts, FakeTransactionSeriesRepository(), clock)
    private val undo = UndoSaveTransactionUseCase(transactions, clock)

    @Test
    fun `GIVEN a pending entry WHEN marking paid THEN it is paid today and undo brings it back`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))

        val result = useCase("t", settled = true)

        assertEquals(TODAY, transactions.get("t")!!.date)
        assertTrue(transactions.get("t")!!.settled)
        undo((result as FinanceResult.Success).value)
        assertFalse(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN a paid entry WHEN marking pending THEN the paid mark is cleared`() = runTest {
        transactions.upsert(transaction("t", settled = true))

        useCase("t", settled = false)

        assertFalse(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN an installment paid by hand on a settling account WHEN marking pending THEN it really is pending`() =
        runTest {
            transactions.upsert(transaction("t", settled = true, seriesId = "s", installmentNumber = 1))

            val result = useCase("t", settled = false)

            val stored = transactions.get("t")!!
            assertFalse(stored.settled)
            assertFalse(stored.autoSettle)
            val ledger = Ledger(accounts.stored, listOf(stored), TODAY)
            assertEquals(TransactionStatus.PENDING, ledger.status(stored))
            undo((result as FinanceResult.Success).value)
            assertEquals(TODAY, transactions.get("t")!!.date)
            assertTrue(transactions.get("t")!!.settled)
            assertTrue(transactions.get("t")!!.autoSettle)
        }

    @Test
    fun `GIVEN an installment on the statement WHEN taking it off THEN it becomes pending and a second ask changes nothing`() =
        runTest {
            transactions.upsert(transaction("t", seriesId = "s", installmentNumber = 1))

            useCase("t", settled = false)

            assertFalse(transactions.get("t")!!.autoSettle)
            val again = useCase("t", settled = false)
            assertEquals(FinanceError.NoChange, (again as FinanceResult.Failure).error)
        }

    @Test
    fun `GIVEN an entry in the future WHEN marking paid THEN it moves to today`() = runTest {
        transactions.upsert(transaction("t", date = TODAY.plus(2, DateTimeUnit.DAY)))

        useCase("t", settled = true)

        assertEquals(TODAY, transactions.get("t")?.date)
        assertTrue(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN an installment dated in the future WHEN marking paid THEN it is paid on its date and keeps the mark`() =
        runTest {
            listOf(
                TODAY.plus(1, DateTimeUnit.DAY),
                TODAY.plus(1, DateTimeUnit.MONTH),
            ).forEachIndexed { index, date ->
                val id = "t$index"
                transactions.upsert(
                    transaction(id, date = date, seriesId = "s", installmentNumber = index + 1, onNextStatement = index == 1),
                )

                val result = useCase(id, settled = true)

                val stored = transactions.get(id)!!
                assertTrue(stored.settled)
                assertEquals(date, stored.date)
                assertEquals(index == 1, stored.onNextStatement)
                assertIs<FinanceResult.Success<*>>(result)
                undo((result as FinanceResult.Success).value)
                assertFalse(transactions.get(id)!!.settled)
            }
        }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking pending THEN it is pending with the same date`() = runTest {
        val date = TODAY.plus(1, DateTimeUnit.MONTH)
        transactions.upsert(transaction("t", date = date, settled = true, seriesId = "s", installmentNumber = 2))

        useCase("t", settled = false)

        assertFalse(transactions.get("t")!!.settled)
        assertEquals(date, transactions.get("t")?.date)
    }

    @Test
    fun `GIVEN a monthly occurrence in the future WHEN marking paid THEN it moves to today in the same month`() =
        runTest {
            val tomorrow = TODAY.plus(1, DateTimeUnit.DAY)
            transactions.upsert(transaction("m", date = tomorrow, seriesId = "s", occurrenceMonth = YearMonth(2026, 6)))

            useCase("m", settled = true)

            assertEquals(TODAY, transactions.get("m")?.date)
            assertEquals(YearMonth(2026, 6), transactions.get("m")?.occurrenceMonth)
        }

    @Test
    fun `GIVEN an adjustment or a missing entry WHEN marking THEN it fails`() = runTest {
        transactions.upsert(transaction("adj", TransactionType.ADJUSTMENT, 500L, settled = true))

        assertEquals(FinanceError.NotEditableTransaction, (useCase("adj", false) as FinanceResult.Failure).error)
        assertIs<FinanceResult.Failure>(useCase("none", true))
    }

    @Test
    fun `GIVEN an entry already in the asked state WHEN marking again THEN nothing is written`() = runTest {
        val paid = transaction("t", date = TODAY.minus(3, DateTimeUnit.DAY), settled = true)
        transactions.upsert(paid)

        val result = useCase("t", settled = true)

        assertEquals(FinanceError.NoChange, (result as FinanceResult.Failure).error)
        assertEquals(paid, transactions.get("t"))
        transactions.upsert(transaction("p", settled = false))
        assertEquals(FinanceError.NoChange, (useCase("p", settled = false) as FinanceResult.Failure).error)
    }

    @Test
    fun `GIVEN an installment of any date WHEN paying THEN it is paid on its date without asking and undo is exact`() =
        runTest {
            val cases = listOf(
                Triple("overdue", TODAY.minus(1, DateTimeUnit.MONTH), false),
                Triple("today", TODAY, false),
                Triple("future", TODAY.plus(3, DateTimeUnit.DAY), false),
                Triple("next", TODAY.minus(1, DateTimeUnit.MONTH), true),
            )
            cases.forEach { (id, date, next) ->
                val pending = transaction(
                    id,
                    date = date,
                    seriesId = "s",
                    installmentNumber = 1,
                    autoSettle = false,
                    onNextStatement = next,
                )
                transactions.upsert(pending)

                val result = useCase(id, settled = true)

                val stored = transactions.get(id)!!
                assertEquals(date, stored.date, id)
                assertTrue(stored.settled, id)
                assertEquals(next, stored.onNextStatement, id)
                undo((result as FinanceResult.Success).value)
                assertEquals(pending, transactions.get(id), id)
            }
        }

    @Test
    fun `GIVEN an installment taken off the statement WHEN paying it again THEN it is paid on its date`() = runTest {
        transactions.upsert(transaction("t", date = TODAY, seriesId = "s", installmentNumber = 1))
        useCase("t", settled = false)

        useCase("t", settled = true)

        assertEquals(TODAY, transactions.get("t")?.date)
        assertTrue(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN an overdue entry WHEN paying without a choice THEN a date is required and nothing is written`() =
        runTest {
            val overdue = transaction("t", date = TODAY.minus(1, DateTimeUnit.DAY))
            transactions.upsert(overdue)

            val result = useCase("t", settled = true)

            assertEquals(FinanceError.PaymentDateRequired, (result as FinanceResult.Failure).error)
            assertEquals(overdue, transactions.get("t"))
        }

    @Test
    fun `GIVEN an overdue entry WHEN it was paid on its date THEN the date stays and undo is exact`() = runTest {
        val date = TODAY.minus(5, DateTimeUnit.DAY)
        val overdue = transaction("t", date = date, autoSettle = false)
        transactions.upsert(overdue)

        val result = useCase("t", settled = true, overduePayment = OverduePayment.ON_ITS_DATE)

        assertEquals(date, transactions.get("t")?.date)
        assertTrue(transactions.get("t")!!.settled)
        undo((result as FinanceResult.Success).value)
        assertEquals(overdue, transactions.get("t"))
    }

    @Test
    fun `GIVEN an overdue monthly occurrence WHEN it was paid today THEN both dates are today and the month stays`() =
        runTest {
            val overdue = transaction(
                "m",
                date = TODAY.minus(1, DateTimeUnit.MONTH),
                seriesId = "s",
                occurrenceMonth = YearMonth(2026, 5),
            )
            transactions.upsert(overdue)

            val result = useCase("m", settled = true, overduePayment = OverduePayment.TODAY)

            val stored = transactions.get("m")!!
            assertEquals(TODAY, stored.date)
            assertTrue(stored.settled)
            assertEquals(YearMonth(2026, 5), stored.occurrenceMonth)
            undo((result as FinanceResult.Success).value)
            assertEquals(overdue, transactions.get("m"))
        }

    @Test
    fun `GIVEN future entries of every kind WHEN paying THEN they move to today and undo is exact`() = runTest {
        val date = TODAY.plus(1, DateTimeUnit.MONTH)
        val entries = listOf(
            transaction("simple", date = date),
            transaction("income", TransactionType.INCOME, 1_000L, date = date),
            transaction("monthly", date = date, seriesId = "s", occurrenceMonth = YearMonth(2026, 7)),
            transaction("transfer", TransactionType.TRANSFER, date = date, counterAccountId = "b"),
            transaction(
                "foreign",
                TransactionType.TRANSFER,
                date = date,
                counterAccountId = "usd",
                counterAmountCents = 200L,
            ),
        )
        entries.forEach { entry ->
            transactions.upsert(entry)

            val result = useCase(entry.id, settled = true)

            val stored = transactions.get(entry.id)!!
            assertEquals(TODAY, stored.date, entry.id)
            assertTrue(stored.settled, entry.id)
            assertEquals(entry.occurrenceMonth, stored.occurrenceMonth, entry.id)
            undo((result as FinanceResult.Success).value)
            assertEquals(entry, transactions.get(entry.id), entry.id)
        }
    }

    @Test
    fun `GIVEN a pending adjustment WHEN paying THEN it is not payable`() = runTest {
        val adjustment = transaction("adj", TransactionType.ADJUSTMENT, 500L)
        transactions.upsert(adjustment)

        val result = useCase("adj", settled = true)

        assertEquals(FinanceError.NotEditableTransaction, (result as FinanceResult.Failure).error)
        assertEquals(adjustment, transactions.get("adj"))
    }
}
