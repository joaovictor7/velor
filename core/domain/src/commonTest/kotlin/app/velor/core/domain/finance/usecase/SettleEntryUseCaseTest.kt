package app.velor.core.domain.finance.usecase

import kotlinx.datetime.minus
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class SettleEntryUseCaseTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val accounts = FakeFinancialAccountRepository(listOf(account("a"), account("b")))
    private val gate = CompletableDeferred<Unit>()
    private val gated = object : FinancialTransactionRepository by transactions {
        override suspend fun get(id: String): FinancialTransaction? {
            gate.await()
            return transactions.get(id)
        }
    }

    private fun useCase(repository: FinancialTransactionRepository = transactions) = SettleEntryUseCase(
        SetTransactionSettledUseCase(repository, accounts, FakeTransactionSeriesRepository(), clock),
        UndoSaveTransactionUseCase(repository, clock),
        clock,
    )

    @Test
    fun `GIVEN a pending expense WHEN paying THEN it is paid and the outcome undoes it`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))

        val outcome = useCase()("t", paid = true)

        assertIs<SettleEntryUseCase.Outcome.Paid>(outcome)
        assertEquals(false, outcome.income)
        assertEquals(TODAY, transactions.get("t")!!.date)
        assertTrue(transactions.get("t")!!.settled)
        outcome.undo()
        assertFalse(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN a pending income WHEN paying THEN the outcome says it was received`() = runTest {
        transactions.upsert(
            transaction("t", type = TransactionType.INCOME, amountCents = 1_000L, date = TODAY),
        )

        val outcome = useCase()("t", paid = true)

        assertIs<SettleEntryUseCase.Outcome.Paid>(outcome)
        assertEquals(true, outcome.income)
    }

    @Test
    fun `GIVEN an entry already paid WHEN paying THEN nothing changes`() = runTest {
        transactions.upsert(transaction("t", settled = true))

        assertEquals(SettleEntryUseCase.Outcome.Unchanged, useCase()("t", paid = true))
    }

    @Test
    fun `GIVEN an overdue entry WHEN paying without saying when THEN it asks and nothing is written`() = runTest {
        transactions.upsert(transaction("t", date = LocalDate(2026, 6, 1)))

        assertEquals(SettleEntryUseCase.Outcome.PaymentDateRequired, useCase()("t", paid = true))
        assertFalse(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN a missing entry WHEN paying THEN it fails`() = runTest {
        assertEquals(SettleEntryUseCase.Outcome.Failed, useCase()("missing", paid = true))
    }

    @Test
    fun `GIVEN a payment in progress WHEN paying the same entry again THEN the second ask is ignored`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))
        val useCase = useCase(gated)

        val first = async { useCase("t", paid = true) }
        runCurrent()
        val second = useCase("t", paid = true)
        gate.complete(Unit)

        assertEquals(SettleEntryUseCase.Outcome.InProgress, second)
        assertIs<SettleEntryUseCase.Outcome.Paid>(first.await())
        assertEquals(SettleEntryUseCase.Outcome.Unchanged, useCase("t", paid = true))
    }

    @Test
    fun `GIVEN a paid entry WHEN marking it pending THEN it is pending and the outcome restores the exact entry`() =
        runTest {
            val paid = transaction("t", date = LocalDate(2026, 6, 12), settled = true)
            transactions.upsert(paid)

            val outcome = useCase()("t", paid = false)

            assertIs<SettleEntryUseCase.Outcome.MarkedPending>(outcome)
            assertEquals(false, outcome.income)
            assertFalse(transactions.get("t")!!.settled)
            outcome.undo()
            assertEquals(paid, transactions.get("t"))
        }

    @Test
    fun `GIVEN a paid income WHEN marking it pending THEN the outcome says it was an income`() = runTest {
        transactions.upsert(transaction("t", type = TransactionType.INCOME, amountCents = 1_000L, settled = true))

        val outcome = useCase()("t", paid = false)

        assertIs<SettleEntryUseCase.Outcome.MarkedPending>(outcome)
        assertEquals(true, outcome.income)
    }

    @Test
    fun `GIVEN a pending entry WHEN marking it pending THEN nothing changes`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))

        assertEquals(SettleEntryUseCase.Outcome.Unchanged, useCase()("t", paid = false))
    }

    @Test
    fun `GIVEN a balance adjustment WHEN marking it pending THEN it fails and stays as it was`() = runTest {
        transactions.upsert(transaction("t", type = TransactionType.ADJUSTMENT, settled = true))

        assertEquals(SettleEntryUseCase.Outcome.Failed, useCase()("t", paid = false))
        assertEquals(TODAY, transactions.get("t")!!.date)
        assertTrue(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking it pending THEN undo restores the paid mark with the date and autoSettle`() =
        runTest {
            val date = TODAY.plus(1, DateTimeUnit.MONTH)
            transactions.upsert(transaction("t", date = date, settled = true, seriesId = "s", installmentNumber = 2))

            val outcome = useCase()("t", paid = false)

            assertIs<SettleEntryUseCase.Outcome.MarkedPending>(outcome)
            assertFalse(transactions.get("t")!!.settled)
            assertEquals(date, transactions.get("t")?.date)
            outcome.undo()
            assertEquals(date, transactions.get("t")!!.date)
            assertTrue(transactions.get("t")!!.settled)
            assertTrue(transactions.get("t")!!.autoSettle)
        }

    @Test
    fun `GIVEN a paid transfer WHEN marking it pending THEN both balances are given back and undo takes them again`() =
        runTest {
            transactions.upsert(
                transaction(
                    "t",
                    type = TransactionType.TRANSFER,
                    amountCents = -1_000L,
                    accountId = "a",
                    counterAccountId = "b",
                    settled = true,
                ),
            )
            suspend fun balances() = Ledger(accounts.stored, listOf(transactions.get("t")!!), TODAY)
                .let { it.balance("a") to it.balance("b") }
            assertEquals(-1_000L to 1_000L, balances())

            val outcome = useCase()("t", paid = false)

            assertEquals(0L to 0L, balances())
            assertIs<SettleEntryUseCase.Outcome.MarkedPending>(outcome).undo()
            assertEquals(-1_000L to 1_000L, balances())
        }

    @Test
    fun `GIVEN an entry just paid WHEN the opposite arrives at once THEN it is ignored and the payment stays`() =
        runTest {
            transactions.upsert(transaction("t", date = TODAY))
            val useCase = useCase()

            assertIs<SettleEntryUseCase.Outcome.Paid>(useCase("t", paid = true))
            clock.now = NOW + 100.milliseconds
            val second = useCase("t", paid = false)

            assertEquals(SettleEntryUseCase.Outcome.InProgress, second)
            assertEquals(TODAY, transactions.get("t")!!.date)
            assertTrue(transactions.get("t")!!.settled)
        }

    @Test
    fun `GIVEN an entry just marked pending WHEN paying arrives at once THEN it is ignored and it stays pending`() =
        runTest {
            transactions.upsert(transaction("t", settled = true))
            val useCase = useCase()

            assertIs<SettleEntryUseCase.Outcome.MarkedPending>(useCase("t", paid = false))
            clock.now = NOW + 100.milliseconds

            assertEquals(SettleEntryUseCase.Outcome.InProgress, useCase("t", paid = true))
            assertFalse(transactions.get("t")!!.settled)
        }

    @Test
    fun `GIVEN an entry just paid WHEN the same state arrives again THEN it is unchanged`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))
        val useCase = useCase()

        useCase("t", paid = true)

        assertEquals(SettleEntryUseCase.Outcome.Unchanged, useCase("t", paid = true))
    }

    @Test
    fun `GIVEN an entry paid a while ago WHEN marking it pending THEN it is not held back`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))
        val useCase = useCase()

        useCase("t", paid = true)
        clock.now = NOW + 1.seconds

        assertIs<SettleEntryUseCase.Outcome.MarkedPending>(useCase("t", paid = false))
        assertFalse(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN an entry just paid WHEN the clock goes back and the opposite arrives THEN it is not held back`() =
        runTest {
            transactions.upsert(transaction("t", date = TODAY))
            val useCase = useCase()

            useCase("t", paid = true)
            clock.now = NOW - 100.milliseconds

            assertIs<SettleEntryUseCase.Outcome.MarkedPending>(useCase("t", paid = false))
            assertFalse(transactions.get("t")!!.settled)
        }

    @Test
    fun `GIVEN a change just made on one entry WHEN another entry is changed THEN it is not held back`() = runTest {
        transactions.upsert(transaction("t", date = TODAY))
        transactions.upsert(transaction("u", settled = true))
        val useCase = useCase()

        useCase("t", paid = true)

        assertIs<SettleEntryUseCase.Outcome.MarkedPending>(useCase("u", paid = false))
        assertTrue(transactions.get("t")!!.settled)
    }

    @Test
    fun `GIVEN a change in progress WHEN the opposite arrives THEN it is ignored`() = runTest {
        transactions.upsert(transaction("t", settled = true))
        val useCase = useCase(gated)

        val first = async { useCase("t", paid = false) }
        runCurrent()
        val second = useCase("t", paid = true)
        gate.complete(Unit)

        assertEquals(SettleEntryUseCase.Outcome.InProgress, second)
        assertIs<SettleEntryUseCase.Outcome.MarkedPending>(first.await())
    }

    @Test
    fun `GIVEN each kind of payment WHEN paying THEN moved to today is said only when the date changes`() = runTest {
        val overdue = TODAY.minus(2, DateTimeUnit.DAY)
        val future = TODAY.plus(2, DateTimeUnit.DAY)
        transactions.upsert(transaction("today", date = TODAY))
        transactions.upsert(transaction("future", date = future))
        transactions.upsert(transaction("own", date = overdue))
        transactions.upsert(transaction("moved", date = overdue))
        transactions.upsert(transaction("part", date = future, seriesId = "s", installmentNumber = 1))
        val useCase = useCase()

        suspend fun moved(id: String, payment: OverduePayment? = null) =
            assertIs<SettleEntryUseCase.Outcome.Paid>(useCase(id, true, payment)).movedToToday

        assertFalse(moved("today"))
        assertTrue(moved("future"))
        assertFalse(moved("own", OverduePayment.ON_ITS_DATE))
        assertTrue(moved("moved", OverduePayment.TODAY))
        assertFalse(moved("part"))
    }

    @Test
    fun `GIVEN the date was asked WHEN confirming at once THEN it is not held back and a second confirm writes once`() =
        runTest {
            val date = TODAY.minus(2, DateTimeUnit.DAY)
            transactions.upsert(transaction("t", date = date))
            val useCase = useCase()
            assertEquals(SettleEntryUseCase.Outcome.PaymentDateRequired, useCase("t", paid = true))

            val first = useCase("t", paid = true, overduePayment = OverduePayment.TODAY)
            val second = useCase("t", paid = true, overduePayment = OverduePayment.ON_ITS_DATE)

            assertIs<SettleEntryUseCase.Outcome.Paid>(first)
            assertEquals(SettleEntryUseCase.Outcome.Unchanged, second)
            assertEquals(TODAY, transactions.get("t")?.date)
            first.undo()
            assertEquals(date, transactions.get("t")?.date)
            assertFalse(transactions.get("t")!!.settled)
        }
}
